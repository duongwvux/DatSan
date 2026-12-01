import { delay, http, HttpResponse } from 'msw'
import type {
  BookingResultRequest,
  BookingStatus,
  CreateGuestBookingRequest,
  OwnerCancelBookingRequest,
} from '@/entities/booking'
import type {
  Court,
  CourtOpeningHour,
  CreateBlockRequest,
  PriceRule,
  PriceRuleRequest,
} from '@/entities/court'
import type { CreateBlacklistEntryRequest } from '@/entities/blacklist'
import type { CreateAnnouncementRequest, CreateDiscountCodeRequest, DiscountCode } from '@/entities/offer'
import type { CompleteRefundRequest } from '@/entities/refund'
import type { CommissionLine, OwnerStatistics, StatisticsPoint } from '@/entities/revenue'
import type { OwnerVenue, UpdateOwnerVenueRequest, UpdatePayoutAccountRequest } from '@/entities/venue'
import { db, randomCode, uid, type MockBooking, type MockCourt, type MockUser, type MockVenue } from '../db'
import {
  findUser,
  notify,
  occupyingBookings,
  openRefund,
  ownerVenue,
  priceInvoice,
  publishCourtChange,
  sportName,
  toOwnerBooking,
  toRefundListItem,
  transition,
  venueOfCourt,
} from '../logic'
import { DAY, iso, overlaps, toMinutes, vnDate } from '../time'
import { checkBookingRequest, confirmedCountSameDay } from './bookings'
import { toAnnouncement } from './venues'
import { api, error, guarded, invalidState, notFound, paginate, param, validation } from '../utils'

const noVenue = () => error(404, 'RESOURCE_NOT_FOUND', 'Bạn chưa có địa điểm.')

function toOwnerVenue(venue: MockVenue): OwnerVenue {
  return {
    id: venue.id,
    name: venue.name,
    address: venue.address,
    district: venue.district,
    description: venue.description,
    location: venue.location,
    amenities: venue.amenities,
    images: venue.imageUrls.map((url, index) => ({ id: `${venue.id}-img-${index}`, url })),
    payoutAccount: venue.payout
      ? {
          bankName: venue.payout.bankName,
          accountNumberMasked: `•••• ${venue.payout.accountNumber.slice(-4)}`,
          accountHolder: venue.payout.accountHolder,
        }
      : null,
  }
}

const toCourt = (court: MockCourt): Court => ({ ...court, sportName: sportName(court.sportId) })

function myCourt(user: MockUser, courtId: string) {
  const venue = ownerVenue(user.id)
  return venue ? db.courts.find((court) => court.id === courtId && court.venueId === venue.id) : undefined
}

function myBooking(user: MockUser, bookingId: string) {
  const venue = ownerVenue(user.id)
  const booking = db.bookings.find((item) => item.id === bookingId)
  return venue && booking && venueOfCourt(booking.courtId)?.id === venue.id ? booking : undefined
}

function ruleConflicts(courtId: string, rule: PriceRuleRequest, exceptId?: string) {
  const start = toMinutes(rule.startTime)
  const end = toMinutes(rule.endTime)
  return db.priceRules.some((other) => {
    if (other.courtId !== courtId || other.id === exceptId || other.kind !== rule.kind) return false
    if (!overlaps(start, end, toMinutes(other.startTime), toMinutes(other.endTime))) return false
    if (rule.kind === 'WEEKDAY') return (rule.daysOfWeek ?? []).some((day) => other.daysOfWeek?.includes(day))
    if (rule.kind === 'HOLIDAY') return rule.date === other.date
    return true
  })
}

function venueBookings(venue: MockVenue) {
  const courtIds = new Set(db.courts.filter((court) => court.venueId === venue.id).map((court) => court.id))
  return db.bookings.filter((booking) => courtIds.has(booking.courtId))
}

/* ---------- Thống kê ---------- */

function statistics(
  venue: MockVenue,
  from: string,
  to: string,
  granularity: OwnerStatistics['granularity'],
): OwnerStatistics {
  const inRange = venueBookings(venue).filter((booking) => {
    const day = vnDate(new Date(booking.startAt).getTime())
    return day >= from && day <= to
  })
  const revenue = inRange.filter((booking) => ['CONFIRMED', 'COMPLETED', 'NO_SHOW'].includes(booking.status))
  const settled = inRange.filter((booking) => ['COMPLETED', 'NO_SHOW'].includes(booking.status))
  const cancelled = inRange.filter((booking) => ['CANCELLED', 'REFUNDED'].includes(booking.status))
  const refunded = db.refunds
    .filter(
      (refund) => refund.status !== 'PENDING' && inRange.some((booking) => booking.id === refund.bookingId),
    )
    .reduce((sum, refund) => sum + (refund.refundedAmount ?? 0), 0)
  const received = settled.reduce((sum, booking) => sum + booking.actualReceived, 0)

  const bucket = (day: string) => {
    if (granularity === 'MONTH') return `${day.slice(0, 7)}-01`
    if (granularity === 'WEEK') {
      const date = new Date(`${day}T00:00:00Z`)
      const shift = (date.getUTCDay() + 6) % 7
      return new Date(date.getTime() - shift * DAY).toISOString().slice(0, 10)
    }
    return day
  }
  const map = new Map<string, StatisticsPoint>()
  for (
    let ms = new Date(`${from}T00:00:00Z`).getTime();
    ms <= new Date(`${to}T00:00:00Z`).getTime();
    ms += DAY
  ) {
    const key = bucket(new Date(ms).toISOString().slice(0, 10))
    if (!map.has(key)) map.set(key, { period: key, invoicedAmount: 0, actualReceived: 0, bookingCount: 0 })
  }
  for (const booking of revenue) {
    const point = map.get(bucket(vnDate(new Date(booking.startAt).getTime())))
    if (!point) continue
    point.invoicedAmount += booking.invoice.totalAmount
    point.actualReceived += booking.status === 'CONFIRMED' ? 0 : booking.actualReceived
    point.bookingCount += 1
  }

  const courts = db.courts.filter((court) => court.venueId === venue.id && !court.hidden)
  const days =
    Math.round((new Date(`${to}T00:00:00Z`).getTime() - new Date(`${from}T00:00:00Z`).getTime()) / DAY) + 1
  const openMinutes = courts.reduce((sum, court) => {
    const perWeek = court.openingHours
      .filter((h) => !h.closed)
      .reduce((s, h) => s + toMinutes(h.closeTime) - toMinutes(h.openTime), 0)
    return sum + (perWeek / 7) * days
  }, 0)
  const usedMinutes = revenue.reduce(
    (sum, booking) =>
      sum + (new Date(booking.endAt).getTime() - new Date(booking.startAt).getTime()) / 60_000,
    0,
  )
  const total = inRange.filter(
    (booking) => !['HOLD', 'PAYMENT_GRACE', 'EXPIRED'].includes(booking.status),
  ).length

  return {
    from,
    to,
    granularity,
    totalInvoiced: revenue.reduce((sum, booking) => sum + booking.invoice.totalAmount, 0),
    actualReceived: received,
    refundedAmount: refunded,
    commissionDue: Math.round(received * 0.3),
    bookingCount: revenue.length,
    cancelledCount: cancelled.length,
    cancellationRate: total ? cancelled.length / total : 0,
    occupancyRate: openMinutes ? Math.min(1, usedMinutes / openMinutes) : 0,
    pendingApprovalCount: venueBookings(venue).filter((booking) => booking.status === 'PAID').length,
    series: [...map.values()],
  }
}

function toDiscountCode(code: (typeof db.discountCodes)[number]): DiscountCode {
  return {
    id: code.id,
    code: code.code,
    courtIds: code.courtIds,
    courtNames: code.courtIds.map((id) => db.courts.find((court) => court.id === id)?.name ?? ''),
    validFrom: code.validFrom,
    validTo: code.validTo,
    percentOff: code.percentOff,
    status: code.status,
    rejectionReason: code.rejectionReason,
    venueName: db.venues.find((venue) => venue.id === code.venueId)?.name ?? '',
    createdAt: code.createdAt,
  }
}

export { toDiscountCode }

export const ownerHandlers = [
  /* ---------- Địa điểm ---------- */
  http.get(
    api('/owner/venue'),
    guarded('OWNER', ({ user }) => {
      const venue = ownerVenue(user.id)
      return venue ? HttpResponse.json(toOwnerVenue(venue)) : noVenue()
    }),
  ),
  http.patch(
    api('/owner/venue'),
    guarded('OWNER', async ({ request, user }) => {
      await delay(300)
      const venue = ownerVenue(user.id)
      if (!venue) return noVenue()
      const body = (await request.json()) as UpdateOwnerVenueRequest
      if (body.name !== undefined) venue.name = body.name
      if (body.address !== undefined) venue.address = body.address
      if (body.district !== undefined) venue.district = body.district
      if (body.description !== undefined) venue.description = body.description
      if (body.location !== undefined) venue.location = body.location
      if (body.amenities !== undefined) venue.amenities = body.amenities
      if (body.imageUploadIds !== undefined) {
        venue.imageUrls = body.imageUploadIds
          .map((id) => {
            const existing = venue.imageUrls[Number(id.split('-img-')[1])]
            if (id.startsWith(`${venue.id}-img-`) && existing) return existing
            return db.uploads.find((upload) => upload.id === id)?.url ?? ''
          })
          .filter(Boolean)
      }
      return HttpResponse.json(toOwnerVenue(venue))
    }),
  ),
  http.put(
    api('/owner/venue/payout-account'),
    guarded('OWNER', async ({ request, user }) => {
      const venue = ownerVenue(user.id)
      if (!venue) return noVenue()
      const body = (await request.json()) as UpdatePayoutAccountRequest
      venue.payout = {
        bankName: body.bankName,
        bankBin: '970422',
        accountNumber: body.accountNumber,
        accountHolder: body.accountHolder,
      }
      return HttpResponse.json(toOwnerVenue(venue))
    }),
  ),

  /* ---------- Sân con ---------- */
  http.get(
    api('/owner/venue/courts'),
    guarded('OWNER', ({ request, user }) => {
      const venue = ownerVenue(user.id)
      if (!venue) return noVenue()
      return HttpResponse.json(
        paginate(
          db.courts.filter((court) => court.venueId === venue.id).map(toCourt),
          new URL(request.url),
          100,
        ),
      )
    }),
  ),
  http.post(
    api('/owner/venue/courts'),
    guarded('OWNER', async ({ request, user }) => {
      const venue = ownerVenue(user.id)
      if (!venue) return noVenue()
      const body = (await request.json()) as { name: string; sportId: string }
      const court: MockCourt = {
        id: uid(),
        venueId: venue.id,
        name: body.name,
        sportId: body.sportId,
        hidden: false,
        openingHours: [1, 2, 3, 4, 5, 6, 7].map((day) => ({
          dayOfWeek: day,
          openTime: '06:00',
          closeTime: '22:00',
          closed: false,
        })),
      }
      db.courts.push(court)
      db.priceRules.push({
        id: uid(),
        courtId: court.id,
        kind: 'DEFAULT',
        daysOfWeek: null,
        date: null,
        startTime: '05:00',
        endTime: '24:00',
        pricePerHour: 100000,
      })
      return HttpResponse.json(toCourt(court), { status: 201 })
    }),
  ),
  http.patch(
    api('/owner/courts/:courtId'),
    guarded('OWNER', async ({ params, request, user }) => {
      const court = myCourt(user, param(params, 'courtId'))
      if (!court) return notFound()
      const body = (await request.json()) as Partial<MockCourt>
      if (body.name !== undefined) court.name = body.name
      if (body.sportId !== undefined) court.sportId = body.sportId
      if (body.hidden !== undefined) court.hidden = body.hidden
      return HttpResponse.json(toCourt(court))
    }),
  ),
  http.put(
    api('/owner/courts/:courtId/opening-hours'),
    guarded('OWNER', async ({ params, request, user }) => {
      const court = myCourt(user, param(params, 'courtId'))
      if (!court) return notFound()
      const { openingHours } = (await request.json()) as { openingHours: CourtOpeningHour[] }
      if (openingHours.some((hour) => !hour.closed && toMinutes(hour.openTime) >= toMinutes(hour.closeTime)))
        return validation('openingHours', 'INVALID_RANGE', 'Giờ mở cửa phải trước giờ đóng cửa.')
      court.openingHours = openingHours
      return HttpResponse.json(toCourt(court))
    }),
  ),

  /* ---------- Bảng giá ---------- */
  http.get(
    api('/owner/courts/:courtId/price-rules'),
    guarded('OWNER', ({ params, request, user }) => {
      const court = myCourt(user, param(params, 'courtId'))
      if (!court) return notFound()
      return HttpResponse.json(
        paginate(
          db.priceRules.filter((rule) => rule.courtId === court.id),
          new URL(request.url),
          100,
        ),
      )
    }),
  ),
  http.post(
    api('/owner/courts/:courtId/price-rules'),
    guarded('OWNER', async ({ params, request, user }) => {
      const court = myCourt(user, param(params, 'courtId'))
      if (!court) return notFound()
      const body = (await request.json()) as PriceRuleRequest
      if (toMinutes(body.startTime) >= toMinutes(body.endTime))
        return validation('endTime', 'INVALID_RANGE', 'Giờ kết thúc phải sau giờ bắt đầu.')
      if (ruleConflicts(court.id, body))
        return error(409, 'PRICE_RULE_CONFLICT', 'Khoảng giá chồng lấn với một khoảng giá cùng loại.')
      const rule: PriceRule = { ...body, id: uid(), courtId: court.id }
      db.priceRules.push(rule)
      return HttpResponse.json(rule, { status: 201 })
    }),
  ),
  http.patch(
    api('/owner/price-rules/:ruleId'),
    guarded('OWNER', async ({ params, request, user }) => {
      const rule = db.priceRules.find((item) => item.id === param(params, 'ruleId'))
      if (!rule || !myCourt(user, rule.courtId)) return notFound()
      const next = { ...rule, ...((await request.json()) as Partial<PriceRuleRequest>) }
      if (toMinutes(next.startTime) >= toMinutes(next.endTime))
        return validation('endTime', 'INVALID_RANGE', 'Giờ kết thúc phải sau giờ bắt đầu.')
      if (ruleConflicts(rule.courtId, next, rule.id))
        return error(409, 'PRICE_RULE_CONFLICT', 'Khoảng giá chồng lấn với một khoảng giá cùng loại.')
      Object.assign(rule, next)
      return HttpResponse.json(rule)
    }),
  ),
  http.delete(
    api('/owner/price-rules/:ruleId'),
    guarded('OWNER', ({ params, user }) => {
      const index = db.priceRules.findIndex((item) => item.id === param(params, 'ruleId'))
      if (index < 0 || !myCourt(user, db.priceRules[index]!.courtId)) return notFound()
      db.priceRules.splice(index, 1)
      return new HttpResponse(null, { status: 204 })
    }),
  ),

  /* ---------- Khóa lịch ---------- */
  http.get(
    api('/owner/courts/:courtId/blocks'),
    guarded('OWNER', ({ params, request, user }) => {
      const court = myCourt(user, param(params, 'courtId'))
      if (!court) return notFound()
      const items = db.blocks
        .filter((block) => block.courtId === court.id && new Date(block.endAt).getTime() > Date.now() - DAY)
        .sort((a, b) => a.startAt.localeCompare(b.startAt))
      return HttpResponse.json(paginate(items, new URL(request.url), 100))
    }),
  ),
  http.post(
    api('/owner/courts/:courtId/blocks'),
    guarded('OWNER', async ({ params, request, user }) => {
      const court = myCourt(user, param(params, 'courtId'))
      if (!court) return notFound()
      const body = (await request.json()) as CreateBlockRequest
      const start = new Date(body.startAt).getTime()
      const end = new Date(body.endAt).getTime()
      if (!(end > start))
        return validation('endAt', 'INVALID_RANGE', 'Thời điểm kết thúc phải sau thời điểm bắt đầu.')
      const conflicts = occupyingBookings(court.id, start, end).filter(
        (booking) => booking.status !== 'COMPLETED' && booking.status !== 'NO_SHOW',
      )
      if (conflicts.length)
        return error(
          409,
          'BLOCK_CONFLICTS_BOOKING',
          `Khoảng khóa trùng ${conflicts.length} đơn đang chiếm lịch (${conflicts.map((b) => b.bookingCode).join(', ')}).`,
        )
      const block = {
        id: uid(),
        courtId: court.id,
        startAt: body.startAt,
        endAt: body.endAt,
        reason: body.reason,
      }
      db.blocks.push(block)
      publishCourtChange(court.id, block.startAt, block.endAt)
      return HttpResponse.json(block, { status: 201 })
    }),
  ),
  http.delete(
    api('/owner/blocks/:blockId'),
    guarded('OWNER', ({ params, user }) => {
      const index = db.blocks.findIndex((item) => item.id === param(params, 'blockId'))
      const block = db.blocks[index]
      if (!block || !myCourt(user, block.courtId)) return notFound()
      db.blocks.splice(index, 1)
      publishCourtChange(block.courtId, block.startAt, block.endAt)
      return new HttpResponse(null, { status: 204 })
    }),
  ),

  /* ---------- Đơn tại sân ---------- */
  http.get(
    api('/owner/bookings'),
    guarded('OWNER', async ({ request, user }) => {
      await delay(250)
      const venue = ownerVenue(user.id)
      if (!venue) return noVenue()
      const url = new URL(request.url)
      const status = url.searchParams.get('status') as BookingStatus | null
      const type = url.searchParams.get('type')
      const from = url.searchParams.get('from')
      const to = url.searchParams.get('to')
      const items = venueBookings(venue)
        .filter((booking) => {
          const day = vnDate(new Date(booking.startAt).getTime())
          return (
            (!status || booking.status === status) &&
            (!type || booking.bookingType === type) &&
            (!from || day >= from) &&
            (!to || day <= to)
          )
        })
        .sort((a, b) => {
          // Đơn chờ duyệt lên đầu, sau đó theo giờ chơi gần nhất.
          if ((a.status === 'PAID') !== (b.status === 'PAID')) return a.status === 'PAID' ? -1 : 1
          return b.startAt.localeCompare(a.startAt)
        })
        .map(toOwnerBooking)
      return HttpResponse.json(paginate(items, url, Number(url.searchParams.get('size') ?? 20)))
    }),
  ),
  http.post(
    api('/owner/bookings/:bookingId/approvals'),
    guarded('OWNER', async ({ params, user }) => {
      await delay(300)
      const booking = myBooking(user, param(params, 'bookingId'))
      if (!booking) return notFound()
      if (booking.status !== 'PAID') return invalidState()
      if (booking.approvalDeadline && Date.now() >= new Date(booking.approvalDeadline).getTime())
        return error(409, 'APPROVAL_DEADLINE_PASSED', 'Đã quá hạn duyệt đơn.')
      if (
        booking.memberId &&
        confirmedCountSameDay(booking.memberId, new Date(booking.createdAt).getTime()) >= 2
      )
        return error(
          409,
          'CONFIRMED_QUOTA_EXCEEDED',
          'Thành viên đã có 2 đơn được xác nhận trong ngày tạo đơn.',
        )
      booking.confirmedAt = iso(Date.now())
      transition(booking, 'CONFIRMED')
      notify(
        booking.memberId,
        'BOOKING_CONFIRMED',
        'Đơn đã được xác nhận',
        `Chủ sân đã xác nhận đơn ${booking.bookingCode}. Hẹn gặp bạn ở sân!`,
        `/me/bookings/${booking.id}`,
      )
      return HttpResponse.json(toOwnerBooking(booking))
    }),
  ),
  http.post(
    api('/owner/bookings/:bookingId/rejections'),
    guarded('OWNER', async ({ params, request, user }) => {
      const booking = myBooking(user, param(params, 'bookingId'))
      if (!booking) return notFound()
      if (booking.status !== 'PAID') return invalidState()
      const { reason } = (await request.json()) as { reason: string }
      if (!reason?.trim()) return validation('reason', 'REQUIRED', 'Vui lòng nhập lý do.')
      booking.cancelledAt = iso(Date.now())
      booking.cancelReason = reason
      transition(booking, 'CANCELLED', reason)
      openRefund(booking, 'OWNER_REJECTED')
      notify(
        booking.memberId,
        'BOOKING_REJECTED',
        'Đơn bị từ chối',
        `Lý do: ${reason}. Bạn sẽ được hoàn 100% trong 12 giờ.`,
        `/me/bookings/${booking.id}`,
      )
      return HttpResponse.json(toOwnerBooking(booking))
    }),
  ),
  http.post(
    api('/owner/bookings/:bookingId/cancellations'),
    guarded('OWNER', async ({ params, request, user }) => {
      const booking = myBooking(user, param(params, 'bookingId'))
      if (!booking) return notFound()
      if (booking.status !== 'CONFIRMED') return invalidState()
      const body = (await request.json()) as OwnerCancelBookingRequest
      if (!body.reason?.trim()) return validation('reason', 'REQUIRED', 'Vui lòng nhập lý do.')
      booking.cancelledAt = iso(Date.now())
      booking.cancelReason = body.reason
      if (booking.bookingType === 'OWNER_GUEST_BOOKING') {
        if (Date.now() >= new Date(booking.startAt).getTime())
          return error(409, 'GUEST_BOOKING_ALREADY_STARTED', 'Đơn đặt hộ đã tới giờ chơi, không thể hủy.')
        if (booking.actualReceived > 0) {
          if (
            !body.refund ||
            body.refund.refundedAmount !== booking.actualReceived ||
            !body.refund.refundedAt
          )
            return error(
              409,
              'REFUND_AMOUNT_MISMATCH',
              'Số tiền hoàn phải bằng số tiền đã thu và có thời điểm hoàn.',
            )
          const refund = openRefund(booking, 'OWNER_CANCELLED')
          Object.assign(refund, {
            amountDue: booking.actualReceived,
            status: 'COMPLETED',
            refundedAmount: body.refund.refundedAmount,
            refundedAt: body.refund.refundedAt,
            ownerConfirmedAt: iso(Date.now()),
            memberConfirmedAt: iso(Date.now()),
          })
          transition(booking, 'REFUNDED', body.reason)
        } else {
          transition(booking, 'CANCELLED', body.reason)
        }
        return HttpResponse.json(toOwnerBooking(booking))
      }
      transition(booking, 'CANCELLED', body.reason)
      openRefund(booking, 'OWNER_CANCELLED')
      notify(
        booking.memberId,
        'BOOKING_CANCELLED',
        'Chủ sân đã hủy đơn',
        `Lý do: ${body.reason}. Bạn sẽ được hoàn 100% trong 12 giờ.`,
        `/me/bookings/${booking.id}`,
      )
      return HttpResponse.json(toOwnerBooking(booking))
    }),
  ),
  http.post(
    api('/owner/bookings/:bookingId/results'),
    guarded('OWNER', async ({ params, request, user }) => {
      const booking = myBooking(user, param(params, 'bookingId'))
      if (!booking) return notFound()
      if (booking.status !== 'CONFIRMED') return invalidState()
      const end = new Date(booking.endAt).getTime()
      if (Date.now() < end || Date.now() > end + DAY)
        return error(409, 'RESULT_WINDOW_CLOSED', 'Chỉ chốt kết quả trong 24 giờ sau giờ kết thúc.')
      const body = (await request.json()) as BookingResultRequest
      if (booking.bookingType === 'OWNER_GUEST_BOOKING') {
        booking.actualReceived = body.actualReceived ?? booking.actualReceived
        transition(booking, 'COMPLETED')
      } else {
        transition(booking, body.attendance === 'ATTENDED' ? 'COMPLETED' : 'NO_SHOW')
      }
      return HttpResponse.json(toOwnerBooking(booking))
    }),
  ),
  http.put(
    api('/owner/bookings/:bookingId/receipt'),
    guarded('OWNER', async ({ params, request, user }) => {
      const booking = myBooking(user, param(params, 'bookingId'))
      if (!booking || booking.bookingType !== 'OWNER_GUEST_BOOKING') return notFound()
      const { actualReceived } = (await request.json()) as { actualReceived: number }
      if (!(actualReceived >= 0)) return validation('actualReceived', 'INVALID', 'Số tiền không hợp lệ.')
      booking.actualReceived = actualReceived
      return HttpResponse.json(toOwnerBooking(booking))
    }),
  ),
  http.post(
    api('/owner/guest-bookings'),
    guarded('OWNER', async ({ request, user }) => {
      await delay(400)
      const venue = ownerVenue(user.id)
      if (!venue) return noVenue()
      const body = (await request.json()) as CreateGuestBookingRequest
      if (!body.guest?.fullName || !body.guest.dateOfBirth || !body.guest.phone)
        return error(400, 'VALIDATION_FAILED', 'Thiếu thông tin khách.', [
          {
            field: 'guest',
            code: 'GUEST_INFO_REQUIRED',
            message: 'Bắt buộc họ tên, ngày sinh, số điện thoại của khách.',
          },
        ])
      if (venueOfCourt(body.courtId)?.id !== venue.id) return notFound()
      const checked = checkBookingRequest(body, null)
      if (checked instanceof Response) return checked
      const createdAt = iso(Date.now())
      const booking: MockBooking = {
        id: uid(),
        bookingCode: `DS${randomCode(6)}`,
        bookingType: 'OWNER_GUEST_BOOKING',
        courtId: body.courtId,
        memberId: null,
        guest: body.guest,
        status: 'CONFIRMED',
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
        createdAt,
        holdExpiresAt: null,
        graceExpiresAt: null,
        paidAt: null,
        approvalDeadline: null,
        confirmedAt: createdAt,
        cancelledAt: null,
        cancelReason: null,
        actualReceived: body.actualReceived ?? 0,
        resultReminded: false,
        history: [],
        refundId: null,
        reviewId: null,
        autoPayAt: null,
        paymentRequestCreatedAt: null,
      }
      db.bookings.push(booking)
      transition(booking, 'CONFIRMED', 'Đặt hộ khách vãng lai')
      return HttpResponse.json(toOwnerBooking(booking), { status: 201 })
    }),
  ),

  /* ---------- Hoàn tiền ---------- */
  http.get(
    api('/owner/refunds'),
    guarded('OWNER', ({ request, user }) => {
      const venue = ownerVenue(user.id)
      if (!venue) return noVenue()
      const url = new URL(request.url)
      const status = url.searchParams.get('status')
      const ids = new Set(venueBookings(venue).map((booking) => booking.id))
      const items = db.refunds
        .filter((refund) => ids.has(refund.bookingId) && (!status || refund.status === status))
        .sort((a, b) => a.dueAt.localeCompare(b.dueAt))
        .map(toRefundListItem)
      return HttpResponse.json(paginate(items, url))
    }),
  ),
  http.post(
    api('/owner/refunds/:refundId/completions'),
    guarded('OWNER', async ({ params, request, user }) => {
      const refund = db.refunds.find((item) => item.id === param(params, 'refundId'))
      const booking = refund && myBooking(user, refund.bookingId)
      if (!refund || !booking) return notFound()
      if (refund.status !== 'PENDING') return invalidState('Khoản hoàn này đã được xác nhận.')
      const body = (await request.json()) as CompleteRefundRequest
      if (body.refundedAmount !== refund.amountDue)
        return error(409, 'REFUND_AMOUNT_MISMATCH', 'Số tiền đã hoàn phải bằng số tiền cần hoàn.')
      Object.assign(refund, {
        status: 'OWNER_CONFIRMED',
        ownerConfirmedAt: iso(Date.now()),
        refundedAmount: body.refundedAmount,
        refundedAt: body.refundedAt,
        transferReference: body.transferReference,
      })
      notify(
        booking.memberId,
        'REFUND_UPDATED',
        'Chủ sân đã hoàn tiền',
        `Đơn ${booking.bookingCode}: hãy kiểm tra tài khoản và xác nhận đã nhận tiền.`,
        `/me/bookings/${booking.id}`,
      )
      return HttpResponse.json(toRefundListItem(refund))
    }),
  ),

  /* ---------- Thống kê, hoa hồng, sao kê ---------- */
  http.get(
    api('/owner/statistics'),
    guarded('OWNER', async ({ request, user }) => {
      await delay(300)
      const venue = ownerVenue(user.id)
      if (!venue) return noVenue()
      const url = new URL(request.url)
      const to = url.searchParams.get('to') ?? vnDate()
      const from = url.searchParams.get('from') ?? vnDate(Date.now() - 29 * DAY)
      const granularity = (url.searchParams.get('granularity') ?? 'DAY') as OwnerStatistics['granularity']
      return HttpResponse.json(statistics(venue, from, to, granularity))
    }),
  ),
  http.get(
    api('/owner/commissions'),
    guarded('OWNER', ({ request, user }) => {
      const venue = ownerVenue(user.id)
      if (!venue) return noVenue()
      const month = new URL(request.url).searchParams.get('month') ?? vnDate().slice(0, 7)
      const lines: CommissionLine[] = venueBookings(venue)
        .filter(
          (booking) =>
            ['COMPLETED', 'NO_SHOW'].includes(booking.status) &&
            vnDate(new Date(booking.endAt).getTime()).startsWith(month),
        )
        .sort((a, b) => b.endAt.localeCompare(a.endAt))
        .map((booking) => ({
          bookingId: booking.id,
          bookingCode: booking.bookingCode,
          bookingType: booking.bookingType,
          status: booking.status as 'COMPLETED' | 'NO_SHOW',
          endAt: booking.endAt,
          actualReceived: booking.actualReceived,
          commission: Math.round(booking.actualReceived * 0.3),
        }))
      const totalReceived = lines.reduce((sum, line) => sum + line.actualReceived, 0)
      return HttpResponse.json({
        month,
        rate: 0.3,
        totalReceived,
        totalCommission: Math.round(totalReceived * 0.3),
        lines,
      })
    }),
  ),
  http.get(
    api('/owner/commission-statements'),
    guarded('OWNER', ({ request, user }) => {
      const venue = ownerVenue(user.id)
      if (!venue) return noVenue()
      const items = db.statements
        .filter((item) => item.venueId === venue.id)
        .sort((a, b) => b.month.localeCompare(a.month))
      return HttpResponse.json(paginate(items, new URL(request.url), 24))
    }),
  ),
  http.post(
    api('/owner/commission-statements/:statementId/remittances'),
    guarded('OWNER', async ({ params, request, user }) => {
      const venue = ownerVenue(user.id)
      const statement = db.statements.find(
        (item) => item.id === param(params, 'statementId') && item.venueId === venue?.id,
      )
      if (!statement) return notFound()
      if (statement.status !== 'ISSUED') return invalidState('Sao kê đã được nộp.')
      const body = (await request.json()) as { amount: number; remittedAt: string; transferReference: string }
      statement.remittance = {
        amount: body.amount,
        remittedAt: body.remittedAt,
        transferReference: body.transferReference,
      }
      statement.status = 'REMITTED'
      return HttpResponse.json(statement)
    }),
  ),

  /* ---------- Danh sách đen ---------- */
  http.get(
    api('/owner/blacklist-entries'),
    guarded('OWNER', ({ request, user }) => {
      const venue = ownerVenue(user.id)
      if (!venue) return noVenue()
      const url = new URL(request.url)
      const includeRemoved = url.searchParams.get('includeRemoved') === 'true'
      const items = db.blacklist
        .filter((entry) => entry.venueId === venue.id && (includeRemoved || !entry.removedAt))
        .map((entry) => {
          const member = findUser(entry.memberId)
          return {
            id: entry.id,
            member: { fullName: member?.fullName ?? '', accountCode: member?.accountCode ?? '' },
            relatedBookingCode: entry.relatedBookingCode,
            debtAmount: entry.debtAmount,
            reason: entry.reason,
            createdAt: entry.createdAt,
            removedAt: entry.removedAt,
          }
        })
      return HttpResponse.json(paginate(items, url, 100))
    }),
  ),
  http.post(
    api('/owner/blacklist-entries'),
    guarded('OWNER', async ({ request, user }) => {
      const venue = ownerVenue(user.id)
      if (!venue) return noVenue()
      const body = (await request.json()) as CreateBlacklistEntryRequest
      const member = db.users.find((item) => item.accountCode === body.memberAccountCode.trim().toUpperCase())
      if (!member)
        return validation('memberAccountCode', 'NOT_FOUND', 'Không tìm thấy thành viên có mã tài khoản này.')
      if (
        db.blacklist.some(
          (entry) => entry.venueId === venue.id && entry.memberId === member.id && !entry.removedAt,
        )
      )
        return error(409, 'BLACKLIST_ENTRY_EXISTS', 'Thành viên đã ở trong danh sách đen.')
      const entry = {
        id: uid(),
        venueId: venue.id,
        memberId: member.id,
        relatedBookingCode: body.relatedBookingCode || null,
        debtAmount: body.debtAmount,
        reason: body.reason,
        createdAt: iso(Date.now()),
        removedAt: null,
      }
      db.blacklist.push(entry)
      return HttpResponse.json(
        { ...entry, member: { fullName: member.fullName, accountCode: member.accountCode } },
        { status: 201 },
      )
    }),
  ),
  http.delete(
    api('/owner/blacklist-entries/:entryId'),
    guarded('OWNER', ({ params, user }) => {
      const venue = ownerVenue(user.id)
      const entry = db.blacklist.find(
        (item) => item.id === param(params, 'entryId') && item.venueId === venue?.id,
      )
      if (!entry) return notFound()
      entry.removedAt = iso(Date.now())
      return new HttpResponse(null, { status: 204 })
    }),
  ),

  /* ---------- Ưu đãi và thông báo ---------- */
  http.get(
    api('/owner/discount-codes'),
    guarded('OWNER', ({ request, user }) => {
      const venue = ownerVenue(user.id)
      if (!venue) return noVenue()
      const items = db.discountCodes.filter((code) => code.venueId === venue.id).map(toDiscountCode)
      return HttpResponse.json(paginate(items, new URL(request.url), 100))
    }),
  ),
  http.post(
    api('/owner/discount-codes'),
    guarded('OWNER', async ({ request, user }) => {
      const venue = ownerVenue(user.id)
      if (!venue) return noVenue()
      const body = (await request.json()) as CreateDiscountCodeRequest
      const code = body.code.trim().toUpperCase()
      if (db.discountCodes.some((item) => item.code === code))
        return validation('code', 'DUPLICATE', 'Mã này đã tồn tại.')
      const item = {
        id: uid(),
        venueId: venue.id,
        ...body,
        code,
        status: 'PENDING' as const,
        rejectionReason: null,
        usedBy: [],
        createdAt: iso(Date.now()),
      }
      db.discountCodes.push(item)
      return HttpResponse.json(toDiscountCode(item), { status: 201 })
    }),
  ),
  http.get(
    api('/owner/announcements'),
    guarded('OWNER', ({ request, user }) => {
      const venue = ownerVenue(user.id)
      if (!venue) return noVenue()
      const items = db.announcements
        .filter((item) => item.venueId === venue.id)
        .sort((a, b) => b.createdAt.localeCompare(a.createdAt))
        .map(toAnnouncement)
      return HttpResponse.json(paginate(items, new URL(request.url), 100))
    }),
  ),
  http.post(
    api('/owner/announcements'),
    guarded('OWNER', async ({ request, user }) => {
      const venue = ownerVenue(user.id)
      if (!venue) return noVenue()
      const body = (await request.json()) as CreateAnnouncementRequest
      const item = {
        id: uid(),
        venueId: venue.id,
        title: body.title,
        content: body.content,
        imageUrls: body.imageUploadIds
          .map((id) => db.uploads.find((upload) => upload.id === id)?.url ?? '')
          .filter(Boolean),
        status: 'PENDING' as const,
        rejectionReason: null,
        createdAt: iso(Date.now()),
        approvedAt: null,
      }
      db.announcements.push(item)
      return HttpResponse.json(toAnnouncement(item), { status: 201 })
    }),
  ),
]
