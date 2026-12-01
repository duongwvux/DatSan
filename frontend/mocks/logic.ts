import type { Booking, BookingStatus, Invoice, InvoiceLine, OwnerBooking } from '@/entities/booking'
import type { AvailabilitySlot, CourtAvailability, SlotStatus } from '@/entities/court'
import type { NotificationType } from '@/entities/notification'
import type { Refund, RefundListItem, RefundReason } from '@/entities/refund'
import type { VenueDetail, VenueSummary } from '@/entities/venue'
import { publishLocal } from '@/shared/realtime'
import { db, uid, type MockBooking, type MockCourt, type MockRefund, type MockVenue } from './db'
import {
  DAY,
  HOUR,
  MINUTE,
  dayOfWeek,
  iso,
  overlaps,
  toClock,
  toMinutes,
  vnAt,
  vnDate,
  vnMinutes,
} from './time'

/* =================== Tra cứu =================== */

export const findCourt = (courtId: string) => db.courts.find((court) => court.id === courtId)
export const findVenue = (venueId: string) => db.venues.find((venue) => venue.id === venueId)
export const venueOfCourt = (courtId: string) => findVenue(findCourt(courtId)?.venueId ?? '')
export const findUser = (userId: string | null) => db.users.find((user) => user.id === userId)
export const ownerVenue = (userId: string) => db.venues.find((venue) => venue.ownerId === userId)
export const sportName = (sportId: string) => db.sports.find((sport) => sport.id === sportId)?.name ?? ''

/** Trạng thái chiếm lịch (mục 3.2). */
export const OCCUPYING: BookingStatus[] = ['HOLD', 'PAYMENT_GRACE', 'PAID', 'CONFIRMED']

export function occupyingBookings(courtId: string, startMs: number, endMs: number, exceptId?: string) {
  return db.bookings.filter(
    (booking) =>
      booking.courtId === courtId &&
      booking.id !== exceptId &&
      (OCCUPYING.includes(booking.status) ||
        booking.status === 'COMPLETED' ||
        booking.status === 'NO_SHOW') &&
      overlaps(startMs, endMs, new Date(booking.startAt).getTime(), new Date(booking.endAt).getTime()),
  )
}

export function overlappingBlocks(courtId: string, startMs: number, endMs: number) {
  return db.blocks.filter(
    (block) =>
      block.courtId === courtId &&
      overlaps(startMs, endMs, new Date(block.startAt).getTime(), new Date(block.endAt).getTime()),
  )
}

/* =================== Giờ mở cửa và lịch trống =================== */

export function openingFor(court: MockCourt, date: string) {
  const hours = court.openingHours.find((item) => item.dayOfWeek === dayOfWeek(date))
  if (!hours || hours.closed) return null
  return { open: toMinutes(hours.openTime), close: toMinutes(hours.closeTime) }
}

/** Lịch theo ngày: ô 30 phút từ 05:00 đến 24:00; ngoài giờ mở cửa là CLOSED. */
export function availability(court: MockCourt, date: string): CourtAvailability {
  const opening = openingFor(court, date)
  const slots: AvailabilitySlot[] = []
  for (let minute = 5 * 60; minute < 24 * 60; minute += 30) {
    const startMs = vnAt(date, toClock(minute))
    const endMs = startMs + 30 * MINUTE
    let status: SlotStatus = 'AVAILABLE'
    if (court.hidden || !opening || minute < opening.open || minute + 30 > opening.close) status = 'CLOSED'
    else if (overlappingBlocks(court.id, startMs, endMs).length) status = 'BLOCKED'
    else {
      const taken = occupyingBookings(court.id, startMs, endMs)
      if (taken.some((b) => b.status === 'HOLD' || b.status === 'PAYMENT_GRACE')) status = 'HELD'
      if (taken.some((b) => b.status !== 'HOLD' && b.status !== 'PAYMENT_GRACE')) status = 'BOOKED'
    }
    slots.push({ startAt: iso(startMs), endAt: iso(endMs), status })
  }
  return { courtId: court.id, date, slotMinutes: 30, slots }
}

/* =================== Giá =================== */

/** Q10: ngày lễ > theo thứ > mặc định, theo từng đoạn 30 phút. */
function priceAt(courtId: string, date: string, minute: number) {
  const rules = db.priceRules.filter(
    (rule) =>
      rule.courtId === courtId && toMinutes(rule.startTime) <= minute && minute < toMinutes(rule.endTime),
  )
  const holiday = rules.find((rule) => rule.kind === 'HOLIDAY' && rule.date === date)
  if (holiday) return { label: 'Ngày lễ', price: holiday.pricePerHour }
  const weekday = rules.find((rule) => rule.kind === 'WEEKDAY' && rule.daysOfWeek?.includes(dayOfWeek(date)))
  if (weekday) return { label: 'Cuối tuần / theo thứ', price: weekday.pricePerHour }
  const fallback = rules.find((rule) => rule.kind === 'DEFAULT')
  if (fallback)
    return { label: minute >= 17 * 60 ? 'Giờ cao điểm' : 'Giờ thường', price: fallback.pricePerHour }
  return { label: 'Giờ thường', price: 100000 }
}

export function priceInvoice(
  courtId: string,
  startMs: number,
  endMs: number,
  discountPercent = 0,
  code: string | null = null,
): Invoice {
  const date = vnDate(startMs)
  const lines: InvoiceLine[] = []
  for (let ms = startMs; ms < endMs; ms += 30 * MINUTE) {
    const { label, price } = priceAt(courtId, date, vnMinutes(ms))
    const amount = price / 2
    const last = lines[lines.length - 1]
    if (last && last.label === label && last.pricePerHour === price && last.endAt === iso(ms)) {
      last.endAt = iso(ms + 30 * MINUTE)
      last.amount += amount
    } else {
      lines.push({ startAt: iso(ms), endAt: iso(ms + 30 * MINUTE), label, pricePerHour: price, amount })
    }
  }
  const subtotal = lines.reduce((sum, line) => sum + line.amount, 0)
  const discount = Math.round((subtotal * discountPercent) / 100 / 1000) * 1000
  return {
    subtotalAmount: subtotal,
    discountAmount: discount,
    totalAmount: subtotal - discount,
    currency: 'VND',
    discountCode: discountPercent ? code : null,
    lines,
  }
}

export function minPricePerHour(venueId: string) {
  const courtIds = db.courts.filter((court) => court.venueId === venueId).map((court) => court.id)
  const prices = db.priceRules
    .filter((rule) => courtIds.includes(rule.courtId))
    .map((rule) => rule.pricePerHour)
  return prices.length ? Math.min(...prices) : 0
}

/* =================== DTO =================== */

function ratingOf(venue: MockVenue) {
  const reviews = db.reviews.filter((review) => review.venueId === venue.id)
  const count = venue.baseRatingCount + reviews.length
  const sum =
    venue.baseRating * venue.baseRatingCount + reviews.reduce((total, review) => total + review.rating, 0)
  return { ratingAverage: count ? Math.round((sum / count) * 10) / 10 : null, ratingCount: count }
}

function distanceKm(venue: MockVenue, lat?: number, lng?: number) {
  if (lat === undefined || lng === undefined || !venue.location) return null
  const rad = (deg: number) => (deg * Math.PI) / 180
  const dLat = rad(venue.location.lat - lat)
  const dLng = rad(venue.location.lng - lng)
  const a =
    Math.sin(dLat / 2) ** 2 + Math.cos(rad(lat)) * Math.cos(rad(venue.location.lat)) * Math.sin(dLng / 2) ** 2
  return Math.round(6371 * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a)) * 10) / 10
}

export function toVenueSummary(venue: MockVenue, lat?: number, lng?: number): VenueSummary {
  const sportIds = [
    ...new Set(db.courts.filter((c) => c.venueId === venue.id && !c.hidden).map((c) => c.sportId)),
  ]
  return {
    id: venue.id,
    name: venue.name,
    address: venue.address,
    district: venue.district,
    sports: sportIds.map((id) => ({ id, name: sportName(id) })),
    coverImageUrl: venue.imageUrls[0] ?? null,
    ...ratingOf(venue),
    minPricePerHour: minPricePerHour(venue.id),
    location: venue.location,
    featured: venue.featured,
    distanceKm: distanceKm(venue, lat, lng),
  }
}

export function toVenueDetail(venue: MockVenue): VenueDetail {
  const courts = db.courts.filter((court) => court.venueId === venue.id && !court.hidden)
  const owner = findUser(venue.ownerId)
  const firstCourt = courts[0]
  const priceTable = firstCourt
    ? db.priceRules
        .filter((rule) => courts.some((court) => court.id === rule.courtId) && rule.courtId === firstCourt.id)
        .map((rule) => ({
          courtName: 'Tất cả sân',
          label:
            rule.kind === 'DEFAULT'
              ? 'Ngày thường'
              : rule.kind === 'WEEKDAY'
                ? `Thứ ${(rule.daysOfWeek ?? []).map((d) => (d === 7 ? 'CN' : d + 1)).join(', ')}`
                : `Ngày lễ ${rule.date}`,
          startTime: rule.startTime,
          endTime: rule.endTime,
          pricePerHour: rule.pricePerHour,
        }))
    : []
  return {
    ...toVenueSummary(venue),
    description: venue.description,
    imageUrls: venue.imageUrls,
    amenities: venue.amenities,
    courts: courts.map((court) => ({
      id: court.id,
      name: court.name,
      sportId: court.sportId,
      sportName: sportName(court.sportId),
      openingHours: court.openingHours,
    })),
    priceTable,
    owner: { fullName: owner?.fullName ?? 'Chủ sân', phone: owner?.phone ?? null },
    createdAt: venue.createdAt,
  }
}

export function toRefund(refund: MockRefund): Refund {
  return {
    id: refund.id,
    bookingId: refund.bookingId,
    reason: refund.reason,
    amountDue: refund.amountDue,
    status: refund.status,
    dueAt: refund.dueAt,
    ownerConfirmedAt: refund.ownerConfirmedAt,
    memberConfirmedAt: refund.memberConfirmedAt,
    escalatedAt: refund.escalatedAt,
    refundedAmount: refund.refundedAmount,
    refundedAt: refund.refundedAt,
    transferReference: refund.transferReference,
  }
}

export function toBooking(booking: MockBooking): Booking {
  const court = findCourt(booking.courtId)
  const venue = venueOfCourt(booking.courtId)
  const refund = db.refunds.find((item) => item.id === booking.refundId)
  const review = db.reviews.find((item) => item.id === booking.reviewId)
  const end = new Date(booking.endAt).getTime()
  return {
    id: booking.id,
    bookingCode: booking.bookingCode,
    bookingType: booking.bookingType,
    courtId: booking.courtId,
    place: {
      venueId: venue?.id ?? '',
      venueName: venue?.name ?? '',
      venueAddress: venue?.address ?? '',
      courtName: court?.name ?? '',
      sportName: sportName(court?.sportId ?? ''),
    },
    status: booking.status,
    startAt: booking.startAt,
    endAt: booking.endAt,
    invoice: booking.invoice.lines
      ? booking.invoice
      : {
          ...booking.invoice,
          lines: priceInvoice(booking.courtId, new Date(booking.startAt).getTime(), end).lines,
        },
    note: booking.note,
    createdAt: booking.createdAt,
    holdExpiresAt: booking.bookingType === 'MEMBER_BOOKING' ? booking.holdExpiresAt : null,
    graceExpiresAt: booking.bookingType === 'MEMBER_BOOKING' ? booking.graceExpiresAt : null,
    paidAt: booking.paidAt,
    approvalDeadline: booking.approvalDeadline,
    confirmedAt: booking.confirmedAt,
    cancelledAt: booking.cancelledAt,
    cancelReason: booking.cancelReason,
    resultOverdue: booking.status === 'CONFIRMED' && Date.now() > end + DAY,
    refund: refund ? toRefund(refund) : null,
    review: review
      ? {
          id: review.id,
          rating: review.rating,
          content: review.content,
          createdAt: review.createdAt,
          editableUntil: iso(new Date(review.createdAt).getTime() + 7 * DAY),
        }
      : null,
    statusHistory: booking.history,
  }
}

export function toOwnerBooking(booking: MockBooking): OwnerBooking {
  const member = findUser(booking.memberId)
  return {
    ...toBooking(booking),
    member: member
      ? { fullName: member.fullName, accountCode: member.accountCode, phone: member.phone }
      : null,
    guest: booking.guest,
    actualReceived: booking.actualReceived,
    resultDeadline: iso(new Date(booking.endAt).getTime() + DAY),
  }
}

export function toRefundListItem(refund: MockRefund): RefundListItem {
  const booking = db.bookings.find((item) => item.id === refund.bookingId)!
  const venue = venueOfCourt(booking.courtId)
  const member = findUser(booking.memberId)
  const owner = findUser(venue?.ownerId ?? null)
  return {
    ...toRefund(refund),
    bookingCode: booking.bookingCode,
    venueName: venue?.name ?? '',
    courtName: findCourt(booking.courtId)?.name ?? '',
    startAt: booking.startAt,
    member: {
      fullName: member?.fullName ?? '',
      accountCode: member?.accountCode ?? '',
      phone: member?.phone ?? null,
    },
    owner: { fullName: owner?.fullName ?? '', phone: owner?.phone ?? null },
    resolutionDueAt: refund.escalatedAt ? iso(new Date(refund.escalatedAt).getTime() + 48 * HOUR) : null,
    resolution: refund.resolution,
  }
}

/* =================== Thông báo và realtime =================== */

export function notify(
  userId: string | null | undefined,
  type: NotificationType,
  title: string,
  body: string,
  link: string | null,
) {
  if (!userId) return
  const notification = { id: uid(), userId, type, title, body, link, read: false, createdAt: iso(Date.now()) }
  db.notifications.unshift(notification)
  // Chỉ phát cho phiên đang đăng nhập (mỗi trình duyệt một phiên giả).
  if (sessionStorage.getItem('datsan.mock.session') === userId) {
    publishLocal('/user/queue/notifications', { eventId: uid(), notification })
  }
}

function publishBookingChange(booking: MockBooking) {
  const date = vnDate(new Date(booking.startAt).getTime())
  queueMicrotask(() => {
    publishLocal(`/topic/courts/${booking.courtId}/availability/${date}`, {
      eventId: uid(),
      courtId: booking.courtId,
      startAt: booking.startAt,
      endAt: booking.endAt,
      available: !OCCUPYING.includes(booking.status),
    })
    publishLocal('/user/queue/bookings', { eventId: uid(), bookingId: booking.id, status: booking.status })
    publishLocal('/user/queue/owner-bookings', {
      eventId: uid(),
      bookingId: booking.id,
      status: booking.status,
    })
  })
}

export function publishCourtChange(courtId: string, startAt: string, endAt: string) {
  queueMicrotask(() =>
    publishLocal(`/topic/courts/${courtId}/availability/${vnDate(new Date(startAt).getTime())}`, {
      eventId: uid(),
      courtId,
      startAt,
      endAt,
      available: true,
    }),
  )
}

/* =================== Chuyển trạng thái =================== */

export function transition(booking: MockBooking, status: BookingStatus, note: string | null = null) {
  booking.status = status
  booking.history.push({ status, occurredAt: iso(Date.now()), note })
  publishBookingChange(booking)
}

/** Tạo khoản hoàn 100%: hạn 24 giờ nếu thành viên hủy, 12 giờ nếu chủ sân hoặc quá hạn duyệt (Q06). */
export function openRefund(booking: MockBooking, reason: RefundReason) {
  const hours = reason === 'MEMBER_CANCELLED' ? 24 : 12
  const refund: MockRefund = {
    id: uid(),
    bookingId: booking.id,
    reason,
    amountDue: booking.invoice.totalAmount,
    status: 'PENDING',
    dueAt: iso(Date.now() + hours * HOUR),
    ownerConfirmedAt: null,
    memberConfirmedAt: null,
    escalatedAt: null,
    refundedAmount: null,
    refundedAt: null,
    transferReference: null,
    resolution: null,
  }
  db.refunds.push(refund)
  booking.refundId = refund.id
  return refund
}

export function markPaid(booking: MockBooking) {
  if (booking.status !== 'HOLD' && booking.status !== 'PAYMENT_GRACE') return
  const paidAt = Date.now()
  booking.paidAt = iso(paidAt)
  booking.approvalDeadline = iso(Math.min(paidAt + 24 * HOUR, new Date(booking.startAt).getTime() - 2 * HOUR))
  booking.actualReceived = booking.invoice.totalAmount
  booking.autoPayAt = null
  transition(booking, 'PAID')
  const venue = venueOfCourt(booking.courtId)
  notify(
    booking.memberId,
    'BOOKING_PAID',
    'Thanh toán thành công',
    `Đơn ${booking.bookingCode} đang chờ chủ sân xác nhận.`,
    `/me/bookings/${booking.id}`,
  )
  notify(
    venue?.ownerId,
    'BOOKING_PENDING_APPROVAL',
    'Có đơn chờ duyệt',
    `Đơn ${booking.bookingCode} vừa thanh toán, hãy duyệt trước hạn.`,
    '/owner/bookings',
  )
}

/* =================== Tác vụ tự động A1–A5 =================== */

/** Chạy trước mỗi request và theo chu kỳ trong trình duyệt. Chỉ cập nhật khi còn đúng điều kiện. */
export function tick() {
  const nowMs = Date.now()
  let changed = false
  for (const booking of db.bookings) {
    // Mock: giả lập webhook SePay báo đã chuyển khoản.
    if (booking.autoPayAt && nowMs >= booking.autoPayAt && db.settings.autoPay) {
      if (booking.status === 'HOLD' || booking.status === 'PAYMENT_GRACE') {
        markPaid(booking)
        changed = true
      }
    }
    // A1
    if (
      booking.status === 'HOLD' &&
      booking.holdExpiresAt &&
      nowMs >= new Date(booking.holdExpiresAt).getTime()
    ) {
      transition(booking, 'PAYMENT_GRACE')
      changed = true
    }
    // A2 + Q13: trả lại lượt dùng mã
    if (
      booking.status === 'PAYMENT_GRACE' &&
      booking.graceExpiresAt &&
      nowMs >= new Date(booking.graceExpiresAt).getTime()
    ) {
      transition(booking, 'EXPIRED')
      if (booking.invoice.discountCode) {
        const code = db.discountCodes.find((item) => item.code === booking.invoice.discountCode)
        if (code) code.usedBy = code.usedBy.filter((id) => id !== booking.memberId)
      }
      notify(
        booking.memberId,
        'BOOKING_EXPIRED',
        'Đơn đã hết hạn giữ chỗ',
        `Đơn ${booking.bookingCode} chưa được thanh toán kịp nên đã hết hạn.`,
        `/me/bookings/${booking.id}`,
      )
      changed = true
    }
    // A3
    if (
      booking.status === 'PAID' &&
      booking.approvalDeadline &&
      nowMs >= new Date(booking.approvalDeadline).getTime()
    ) {
      booking.cancelledAt = iso(nowMs)
      booking.cancelReason = 'Chủ sân không duyệt kịp hạn'
      transition(booking, 'CANCELLED', booking.cancelReason)
      openRefund(booking, 'APPROVAL_TIMEOUT')
      notify(
        booking.memberId,
        'BOOKING_CANCELLED',
        'Đơn bị hủy do quá hạn duyệt',
        'Bạn sẽ được hoàn 100% trong 12 giờ.',
        `/me/bookings/${booking.id}`,
      )
      changed = true
    }
    // A5
    if (
      booking.status === 'CONFIRMED' &&
      !booking.resultReminded &&
      nowMs >= new Date(booking.endAt).getTime()
    ) {
      booking.resultReminded = true
      notify(
        venueOfCourt(booking.courtId)?.ownerId,
        'BOOKING_RESULT_REMINDER',
        'Nhắc chốt kết quả',
        `Đơn ${booking.bookingCode} đã kết thúc, hãy chốt khách đến hay vắng trong 24 giờ.`,
        '/owner/bookings',
      )
      changed = true
    }
  }
  // A4
  for (const refund of db.refunds) {
    if (refund.status !== 'COMPLETED' && !refund.escalatedAt && nowMs >= new Date(refund.dueAt).getTime()) {
      refund.escalatedAt = iso(nowMs)
      db.users
        .filter((user) => user.roles.includes('ADMIN'))
        .forEach((admin) =>
          notify(
            admin.id,
            'REFUND_ESCALATED',
            'Khoản hoàn tiền quá hạn',
            'Có khoản hoàn tiền quá hạn cần xử lý trong 48 giờ.',
            '/admin/refunds',
          ),
        )
      changed = true
    }
  }
  return changed
}
