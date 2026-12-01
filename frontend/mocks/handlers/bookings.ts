import { delay, http, HttpResponse } from 'msw'
import type { BookingGroup, BookingQuoteRequest } from '@/entities/booking'
import type { PaymentRequest } from '@/entities/payment'
import type { ReviewRequest } from '@/entities/review'
import { db, randomCode, uid, type MockBooking, type MockUser } from '../db'
import {
  availability,
  findCourt,
  notify,
  occupyingBookings,
  openRefund,
  openingFor,
  overlappingBlocks,
  priceInvoice,
  toBooking,
  toRefund,
  transition,
  venueOfCourt,
} from '../logic'
import { DAY, HOUR, MINUTE, iso, vnDate, vnMinutes } from '../time'
import { api, error, guarded, invalidState, notFound, paginate, param } from '../utils'

/* ---------- Kiểm tra chung cho tạo đơn / báo giá / đặt hộ ---------- */

type Checked = {
  startMs: number
  endMs: number
  discount: { percent: number; code: string } | null
}

export function checkBookingRequest(
  body: Pick<BookingQuoteRequest, 'courtId' | 'startAt' | 'endAt' | 'discountCode'>,
  member: MockUser | null,
): Checked | Response {
  const court = findCourt(body.courtId)
  const venue = venueOfCourt(body.courtId)
  if (!court || !venue || court.hidden) return error(409, 'COURT_UNAVAILABLE', 'Sân con không còn nhận đặt.')
  const startMs = new Date(body.startAt).getTime()
  const endMs = new Date(body.endAt).getTime()
  const minutes = (endMs - startMs) / MINUTE
  if (!(minutes >= 60 && minutes <= 240 && minutes % 30 === 0) || vnMinutes(startMs) % 30 !== 0)
    return error(400, 'VALIDATION_FAILED', 'Dữ liệu gửi lên không hợp lệ.', [
      {
        field: 'endAt',
        code: 'INVALID_DURATION',
        message: 'Thời lượng đặt phải từ 60 đến 240 phút, theo bước 30 phút.',
      },
    ])
  const lead = startMs - Date.now()
  if (lead < 3 * HOUR || lead > 30 * DAY)
    return error(400, 'VALIDATION_FAILED', 'Dữ liệu gửi lên không hợp lệ.', [
      {
        field: 'startAt',
        code: 'BOOKING_WINDOW_INVALID',
        message: 'Chỉ đặt trước giờ chơi từ 3 giờ đến 30 ngày.',
      },
    ])
  const date = vnDate(startMs)
  const opening = openingFor(court, date)
  const endMinute = vnMinutes(endMs) === 0 ? 24 * 60 : vnMinutes(endMs)
  if (
    !opening ||
    vnDate(endMs - 1) !== date ||
    vnMinutes(startMs) < opening.open ||
    endMinute > opening.close
  )
    return error(400, 'VALIDATION_FAILED', 'Dữ liệu gửi lên không hợp lệ.', [
      { field: 'startAt', code: 'OUTSIDE_OPENING_HOURS', message: 'Khung giờ nằm ngoài giờ mở cửa.' },
    ])
  if (overlappingBlocks(court.id, startMs, endMs).length)
    return error(409, 'COURT_UNAVAILABLE', 'Sân đang tạm khóa trong khung giờ này.')
  if (occupyingBookings(court.id, startMs, endMs).length)
    return error(409, 'BOOKING_SLOT_TAKEN', 'Khung giờ vừa có người đặt.')
  if (member) {
    if (!member.emailVerified)
      return error(403, 'EMAIL_NOT_VERIFIED', 'Vui lòng xác thực email trước khi đặt sân.')
    if (
      db.blacklist.some(
        (entry) => entry.venueId === venue.id && entry.memberId === member.id && !entry.removedAt,
      )
    )
      return error(403, 'MEMBER_BLACKLISTED', 'Bạn không thể đặt sân tại địa điểm này.')
  }
  let discount: Checked['discount'] = null
  const code = body.discountCode?.trim().toUpperCase()
  if (code) {
    const found = db.discountCodes.find(
      (item) =>
        item.code === code &&
        item.venueId === venue.id &&
        item.status === 'APPROVED' &&
        item.courtIds.includes(court.id) &&
        item.validFrom <= date &&
        date <= item.validTo &&
        (!member || !item.usedBy.includes(member.id)),
    )
    if (!found) return error(409, 'DISCOUNT_CODE_INVALID', 'Mã giảm giá không hợp lệ hoặc đã dùng.')
    discount = { percent: found.percentOff, code: found.code }
  }
  return { startMs, endMs, discount }
}

function confirmedCountSameDay(memberId: string, createdAtMs: number) {
  const day = vnDate(createdAtMs)
  return db.bookings.filter(
    (booking) =>
      booking.memberId === memberId &&
      booking.bookingType === 'MEMBER_BOOKING' &&
      booking.status === 'CONFIRMED' &&
      vnDate(new Date(booking.createdAt).getTime()) === day,
  ).length
}

export { confirmedCountSameDay }

function inGroup(booking: MockBooking, group: BookingGroup) {
  const ended = new Date(booking.endAt).getTime() <= Date.now()
  if (group === 'upcoming')
    return (
      ['HOLD', 'PAYMENT_GRACE', 'PAID'].includes(booking.status) || (booking.status === 'CONFIRMED' && !ended)
    )
  if (group === 'played')
    return ['COMPLETED', 'NO_SHOW'].includes(booking.status) || (booking.status === 'CONFIRMED' && ended)
  return ['CANCELLED', 'REFUNDED', 'EXPIRED'].includes(booking.status)
}

const ownBooking = (user: MockUser, id: string) =>
  db.bookings.find((booking) => booking.id === id && booking.memberId === user.id)

function paymentRequestOf(booking: MockBooking): PaymentRequest {
  const venue = venueOfCourt(booking.courtId)!
  const payout = venue.payout ?? {
    bankName: 'MB Bank',
    bankBin: '970422',
    accountNumber: '0123456789',
    accountHolder: 'DATSAN',
  }
  const amount = booking.invoice.totalAmount
  const qr = `https://img.vietqr.io/image/${payout.bankBin}-${payout.accountNumber}-compact2.png?amount=${amount}&addInfo=${booking.bookingCode}&accountName=${encodeURIComponent(payout.accountHolder)}`
  return {
    id: `pr-${booking.id}`,
    bookingId: booking.id,
    amount,
    currency: 'VND',
    transferContent: booking.bookingCode,
    bankName: payout.bankName,
    accountNumber: payout.accountNumber,
    accountHolder: payout.accountHolder,
    qrImageUrl: qr,
    status:
      booking.status === 'HOLD' || booking.status === 'PAYMENT_GRACE'
        ? 'PENDING'
        : booking.paidAt
          ? 'PAID'
          : 'EXPIRED',
    expiresAt: booking.holdExpiresAt ?? iso(Date.now()),
    createdAt: booking.paymentRequestCreatedAt ?? booking.createdAt,
  }
}

/** Idempotency-Key: lưu kết quả theo (người dùng + route + key). */
const idempotency = new Map<string, { hash: string; bookingId: string }>()

export const bookingHandlers = [
  http.get(
    api('/courts/:courtId/availability'),
    guarded('MEMBER', async ({ params, request }) => {
      await delay(250)
      const court = findCourt(param(params, 'courtId'))
      const date = new URL(request.url).searchParams.get('date')
      if (!court || !date) return notFound()
      return HttpResponse.json(availability(court, date))
    }),
  ),

  http.post(
    api('/booking-quotes'),
    guarded('MEMBER', async ({ request, user }) => {
      await delay(300)
      const body = (await request.json()) as BookingQuoteRequest
      const checked = checkBookingRequest(body, null)
      if (checked instanceof Response) return checked
      // Kiểm tra mã giảm giá riêng cho thành viên này (mỗi mã một lần).
      if (checked.discount) {
        const code = db.discountCodes.find((item) => item.code === checked.discount!.code)
        if (code?.usedBy.includes(user.id))
          return error(409, 'DISCOUNT_CODE_INVALID', 'Bạn đã dùng mã giảm giá này.')
      }
      return HttpResponse.json({
        courtId: body.courtId,
        startAt: iso(checked.startMs),
        endAt: iso(checked.endMs),
        invoice: priceInvoice(
          body.courtId,
          checked.startMs,
          checked.endMs,
          checked.discount?.percent,
          checked.discount?.code ?? null,
        ),
        quotaWarning: confirmedCountSameDay(user.id, Date.now()) >= 2,
      })
    }),
  ),

  http.post(
    api('/bookings'),
    guarded('MEMBER', async ({ request, user }) => {
      await delay(500)
      const key = request.headers.get('Idempotency-Key')
      if (!key) return error(400, 'VALIDATION_FAILED', 'Thiếu Idempotency-Key.')
      const body = (await request.json()) as BookingQuoteRequest
      const hash = JSON.stringify(body)
      const previous = idempotency.get(`${user.id}:/bookings:${key}`)
      if (previous) {
        if (previous.hash !== hash)
          return error(409, 'IDEMPOTENCY_KEY_REUSED', 'Yêu cầu đã được gửi với nội dung khác.')
        const existing = db.bookings.find((booking) => booking.id === previous.bookingId)
        if (existing) return HttpResponse.json(toBooking(existing), { status: 201 })
      }
      const checked = checkBookingRequest(body, user)
      if (checked instanceof Response) return checked
      const createdAt = Date.now()
      const booking: MockBooking = {
        id: uid(),
        bookingCode: `DS${randomCode(6)}`,
        bookingType: 'MEMBER_BOOKING',
        courtId: body.courtId,
        memberId: user.id,
        guest: null,
        status: 'HOLD',
        startAt: iso(checked.startMs),
        endAt: iso(checked.endMs),
        invoice: priceInvoice(
          body.courtId,
          checked.startMs,
          checked.endMs,
          checked.discount?.percent,
          checked.discount?.code ?? null,
        ),
        note: body.note || null,
        createdAt: iso(createdAt),
        holdExpiresAt: iso(createdAt + 5 * MINUTE),
        graceExpiresAt: iso(createdAt + 5 * MINUTE + 90_000),
        paidAt: null,
        approvalDeadline: null,
        confirmedAt: null,
        cancelledAt: null,
        cancelReason: null,
        actualReceived: 0,
        resultReminded: false,
        history: [],
        refundId: null,
        reviewId: null,
        autoPayAt: null,
        paymentRequestCreatedAt: null,
      }
      db.bookings.push(booking)
      transition(booking, 'HOLD')
      if (checked.discount)
        db.discountCodes.find((item) => item.code === checked.discount!.code)?.usedBy.push(user.id)
      idempotency.set(`${user.id}:/bookings:${key}`, { hash, bookingId: booking.id })
      return HttpResponse.json(toBooking(booking), {
        status: 201,
        headers: { Location: `/api/v1/bookings/${booking.id}` },
      })
    }),
  ),

  http.get(
    api('/bookings'),
    guarded('MEMBER', async ({ request, user }) => {
      await delay(300)
      const url = new URL(request.url)
      const group = (url.searchParams.get('group') ?? 'upcoming') as BookingGroup
      const items = db.bookings
        .filter((booking) => booking.memberId === user.id && inGroup(booking, group))
        .sort((a, b) =>
          group === 'upcoming' ? a.startAt.localeCompare(b.startAt) : b.startAt.localeCompare(a.startAt),
        )
        .map(toBooking)
      return HttpResponse.json(paginate(items, url, 10))
    }),
  ),

  http.get(
    api('/bookings/:bookingId'),
    guarded('MEMBER', ({ params, user }) => {
      const booking = ownBooking(user, param(params, 'bookingId'))
      return booking ? HttpResponse.json(toBooking(booking)) : notFound()
    }),
  ),

  http.post(
    api('/bookings/:bookingId/cancellations'),
    guarded('MEMBER', async ({ params, request, user }) => {
      await delay(300)
      const booking = ownBooking(user, param(params, 'bookingId'))
      if (!booking) return notFound()
      const { reason } = ((await request.json().catch(() => ({}))) ?? {}) as { reason?: string | null }
      if (booking.status === 'HOLD' || booking.status === 'PAYMENT_GRACE') {
        booking.cancelledAt = iso(Date.now())
        booking.cancelReason = reason || 'Thành viên hủy khi chưa thanh toán'
        booking.autoPayAt = null
        transition(booking, 'CANCELLED', booking.cancelReason)
        return HttpResponse.json(toBooking(booking))
      }
      if (booking.status === 'PAID' || booking.status === 'CONFIRMED') {
        if (new Date(booking.startAt).getTime() - Date.now() < 12 * HOUR)
          return error(
            409,
            'BOOKING_CANCELLATION_WINDOW_CLOSED',
            'Đã quá mốc 12 giờ trước giờ chơi, không thể hủy.',
          )
        booking.cancelledAt = iso(Date.now())
        booking.cancelReason = reason || 'Thành viên hủy đơn'
        transition(booking, 'CANCELLED', booking.cancelReason)
        openRefund(booking, 'MEMBER_CANCELLED')
        notify(
          venueOfCourt(booking.courtId)?.ownerId,
          'REFUND_UPDATED',
          'Thành viên hủy đơn, cần hoàn tiền',
          `Đơn ${booking.bookingCode} bị hủy. Hãy hoàn ${booking.invoice.totalAmount.toLocaleString('vi-VN')} ₫ trong 24 giờ.`,
          '/owner/refunds',
        )
        return HttpResponse.json(toBooking(booking))
      }
      return invalidState()
    }),
  ),

  http.post(
    api('/bookings/:bookingId/payment-requests'),
    guarded('MEMBER', ({ params, user }) => {
      const booking = ownBooking(user, param(params, 'bookingId'))
      if (!booking) return notFound()
      if (booking.status === 'PAYMENT_GRACE')
        return error(
          409,
          'PAYMENT_GRACE_NO_NEW_REQUEST',
          'Đã hết thời gian giữ chỗ, không tạo mã thanh toán mới.',
        )
      if (booking.status !== 'HOLD') return invalidState()
      if (!booking.paymentRequestCreatedAt) {
        booking.paymentRequestCreatedAt = iso(Date.now())
        if (db.settings.autoPay) booking.autoPayAt = Date.now() + db.settings.autoPaySeconds * 1000
      }
      return HttpResponse.json(paymentRequestOf(booking), { status: 201 })
    }),
  ),

  http.get(
    api('/bookings/:bookingId/payment-requests/current'),
    guarded('MEMBER', ({ params, user }) => {
      const booking = ownBooking(user, param(params, 'bookingId'))
      if (!booking || !booking.paymentRequestCreatedAt) return notFound()
      return HttpResponse.json(paymentRequestOf(booking))
    }),
  ),

  http.post(
    api('/refunds/:refundId/member-confirmations'),
    guarded('MEMBER', ({ params, user }) => {
      const refund = db.refunds.find((item) => item.id === param(params, 'refundId'))
      const booking =
        refund && db.bookings.find((item) => item.id === refund.bookingId && item.memberId === user.id)
      if (!refund || !booking) return notFound()
      if (refund.status !== 'OWNER_CONFIRMED')
        return error(409, 'REFUND_NOT_OWNER_CONFIRMED', 'Chủ sân chưa xác nhận đã hoàn tiền.')
      refund.memberConfirmedAt = iso(Date.now())
      refund.status = 'COMPLETED'
      transition(booking, 'REFUNDED', 'Hai bên đã xác nhận hoàn tiền')
      return HttpResponse.json(toRefund(refund))
    }),
  ),

  http.post(
    api('/bookings/:bookingId/reviews'),
    guarded('MEMBER', async ({ params, request, user }) => {
      const booking = ownBooking(user, param(params, 'bookingId'))
      if (!booking) return notFound()
      if (booking.status !== 'COMPLETED') return invalidState('Chỉ đánh giá đơn đã chơi xong.')
      if (booking.reviewId) return error(409, 'REVIEW_ALREADY_EXISTS', 'Bạn đã đánh giá đơn này.')
      const body = (await request.json()) as ReviewRequest
      const review = {
        id: uid(),
        bookingId: booking.id,
        venueId: venueOfCourt(booking.courtId)!.id,
        authorId: user.id,
        rating: body.rating,
        content: body.content,
        imageUrls: (body.imageUploadIds ?? [])
          .map((id) => db.uploads.find((upload) => upload.id === id)?.url ?? '')
          .filter(Boolean),
        createdAt: iso(Date.now()),
        updatedAt: null,
      }
      db.reviews.push(review)
      booking.reviewId = review.id
      return HttpResponse.json(
        { ...review, authorName: user.fullName, courtName: '', editableUntil: iso(Date.now() + 7 * DAY) },
        { status: 201 },
      )
    }),
  ),

  http.patch(
    api('/reviews/:reviewId'),
    guarded('MEMBER', async ({ params, request, user }) => {
      const review = db.reviews.find(
        (item) => item.id === param(params, 'reviewId') && item.authorId === user.id,
      )
      if (!review) return notFound()
      if (Date.now() > new Date(review.createdAt).getTime() + 7 * DAY)
        return error(409, 'REVIEW_EDIT_WINDOW_CLOSED', 'Đã quá 7 ngày, không sửa được đánh giá.')
      const body = (await request.json()) as ReviewRequest
      review.rating = body.rating
      review.content = body.content
      if (body.imageUploadIds)
        review.imageUrls = body.imageUploadIds
          .map((id) => db.uploads.find((upload) => upload.id === id)?.url ?? '')
          .filter(Boolean)
      review.updatedAt = iso(Date.now())
      return HttpResponse.json({
        ...review,
        authorName: user.fullName,
        courtName: '',
        editableUntil: iso(new Date(review.createdAt).getTime() + 7 * DAY),
      })
    }),
  ),
]
