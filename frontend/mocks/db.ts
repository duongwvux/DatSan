import type { BookingStatus, BookingType, GuestInfo, Invoice } from '@/entities/booking'
import type { CourtBlock, CourtOpeningHour, PriceRule } from '@/entities/court'
import type { ContentStatus } from '@/entities/offer'
import type { OwnerApplicationRequest, OwnerApplicationStatus } from '@/entities/owner-application'
import type { RefundReason, RefundStatus } from '@/entities/refund'
import type { NotificationType } from '@/entities/notification'
import type { Gender, Role } from '@/entities/session'
import type { GeoPoint } from '@/entities/venue'
import { DAY, HOUR, MINUTE, iso, vnAt, vnDateOffset } from './time'

/**
 * Cơ sở dữ liệu giả trong bộ nhớ cho MSW. Lưu vào sessionStorage để tải lại trang không mất dữ liệu demo.
 * Dữ liệu ở đây là dạng "bảng" nội bộ; handler chuyển sang DTO đúng hợp đồng use-case-api.md.
 */

export interface MockUser {
  id: string
  accountCode: string
  fullName: string
  email: string
  password: string
  emailVerified: boolean
  phone: string | null
  avatarUrl: string | null
  roles: Role[]
  gender: Gender | null
  dateOfBirth: string | null
  contactAddress: string | null
  status: 'ACTIVE' | 'LOCKED'
  lockReason: string | null
  lockedAt: string | null
  createdAt: string
  failedLogins: number
  loginLockedUntil: number | null
}

export interface MockSport {
  id: string
  code: string
  name: string
}

export interface MockVenue {
  id: string
  ownerId: string
  name: string
  address: string
  district: string
  description: string
  location: GeoPoint | null
  amenities: string[]
  imageUrls: string[]
  featured: boolean
  payout: { bankName: string; bankBin: string; accountNumber: string; accountHolder: string } | null
  /** Điểm sao và số lượt nền (đánh giá trước khi có hệ thống), cộng với đánh giá thật. */
  baseRating: number
  baseRatingCount: number
  createdAt: string
}

export interface MockCourt {
  id: string
  venueId: string
  name: string
  sportId: string
  hidden: boolean
  openingHours: CourtOpeningHour[]
}

export interface MockBooking {
  id: string
  bookingCode: string
  bookingType: BookingType
  courtId: string
  memberId: string | null
  guest: GuestInfo | null
  status: BookingStatus
  startAt: string
  endAt: string
  invoice: Invoice
  note: string | null
  createdAt: string
  holdExpiresAt: string | null
  graceExpiresAt: string | null
  paidAt: string | null
  approvalDeadline: string | null
  confirmedAt: string | null
  cancelledAt: string | null
  cancelReason: string | null
  actualReceived: number
  resultReminded: boolean
  history: Array<{ status: BookingStatus; occurredAt: string; note: string | null }>
  refundId: string | null
  reviewId: string | null
  /** Mock: thời điểm giả lập webhook chuyển khoản thành công. */
  autoPayAt: number | null
  paymentRequestCreatedAt: string | null
}

export interface MockRefund {
  id: string
  bookingId: string
  reason: RefundReason
  amountDue: number
  status: RefundStatus
  dueAt: string
  ownerConfirmedAt: string | null
  memberConfirmedAt: string | null
  escalatedAt: string | null
  refundedAmount: number | null
  refundedAt: string | null
  transferReference: string | null
  resolution: { note: string; contactedParties: string[]; resolvedAt: string } | null
}

export interface MockReview {
  id: string
  bookingId: string
  venueId: string
  authorId: string
  rating: number
  content: string
  imageUrls: string[]
  createdAt: string
  updatedAt: string | null
}

export interface MockNotification {
  id: string
  userId: string
  type: NotificationType
  title: string
  body: string
  link: string | null
  read: boolean
  createdAt: string
}

export interface MockUpload {
  id: string
  ownerId: string
  fileName: string
  contentType: string
  sizeBytes: number
  url: string
  isPublic: boolean
}

export interface MockApplication {
  id: string
  applicantId: string
  status: OwnerApplicationStatus
  data: Omit<OwnerApplicationRequest, 'documents'>
  documents: Array<{ type: OwnerApplicationRequest['documents'][number]['type']; uploadId: string }>
  submittedAt: string
  decidedAt: string | null
  rejectionReason: string | null
}

export interface MockDiscountCode {
  id: string
  venueId: string
  code: string
  courtIds: string[]
  validFrom: string
  validTo: string
  percentOff: number
  status: ContentStatus
  rejectionReason: string | null
  usedBy: string[]
  createdAt: string
}

export interface MockAnnouncement {
  id: string
  venueId: string
  title: string
  content: string
  imageUrls: string[]
  status: ContentStatus
  rejectionReason: string | null
  createdAt: string
  approvedAt: string | null
}

export interface MockBlacklistEntry {
  id: string
  venueId: string
  memberId: string
  relatedBookingCode: string | null
  debtAmount: number
  reason: string
  createdAt: string
  removedAt: string | null
}

export interface MockReport {
  id: string
  reporterId: string
  title: string
  content: string
  relatedBookingId: string | null
  attachmentIds: string[]
  status: 'OPEN' | 'RESOLVED'
  createdAt: string
  resolution: { note: string; resolvedAt: string } | null
}

export interface MockStatement {
  id: string
  venueId: string
  month: string
  totalReceived: number
  commissionAmount: number
  status: 'ISSUED' | 'REMITTED' | 'CONFIRMED'
  issuedAt: string
  dueAt: string
  remittance: { amount: number; remittedAt: string; transferReference: string } | null
}

export interface MockDb {
  version: number
  users: MockUser[]
  sports: MockSport[]
  venues: MockVenue[]
  courts: MockCourt[]
  priceRules: PriceRule[]
  blocks: CourtBlock[]
  bookings: MockBooking[]
  refunds: MockRefund[]
  reviews: MockReview[]
  notifications: MockNotification[]
  uploads: MockUpload[]
  applications: MockApplication[]
  discountCodes: MockDiscountCode[]
  announcements: MockAnnouncement[]
  blacklist: MockBlacklistEntry[]
  reports: MockReport[]
  statements: MockStatement[]
  /** Token một lần cho link xác thực email / đặt lại mật khẩu. */
  tokens: Array<{ token: string; userId: string; kind: 'VERIFY' | 'RESET'; expiresAt: number }>
  settings: { autoPay: boolean; autoPaySeconds: number }
}

const DB_VERSION = 3
const STORAGE_KEY = 'datsan.mock.db'

export const uid = () =>
  typeof crypto !== 'undefined' && 'randomUUID' in crypto
    ? crypto.randomUUID()
    : `${Date.now().toString(16)}-${Math.random().toString(16).slice(2)}`

const CODE_CHARS = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789'
export function randomCode(length = 8) {
  return Array.from({ length }, () => CODE_CHARS[Math.floor(Math.random() * CODE_CHARS.length)]).join('')
}

/* ---------------- Dữ liệu khởi tạo ---------------- */

const img = (id: string) => `https://images.unsplash.com/${id}?auto=format&fit=crop&w=1200&q=70`

const SPORTS: MockSport[] = [
  { id: 'sport-badminton', code: 'BADMINTON', name: 'Cầu lông' },
  { id: 'sport-pickleball', code: 'PICKLEBALL', name: 'Pickleball' },
  { id: 'sport-football-5', code: 'FOOTBALL_5', name: 'Bóng đá 5 người' },
  { id: 'sport-football-7', code: 'FOOTBALL_7', name: 'Bóng đá 7 người' },
  { id: 'sport-tennis', code: 'TENNIS', name: 'Quần vợt' },
]

export const DEMO_USER_ID = '5d1e7a2b-0000-4000-8000-000000000001'
export const MEMBER_ID = '5d1e7a2b-0000-4000-8000-000000000002'
const UNVERIFIED_ID = '5d1e7a2b-0000-4000-8000-000000000003'
const LOCKED_ID = '5d1e7a2b-0000-4000-8000-000000000004'
const OWNER2_ID = '5d1e7a2b-0000-4000-8000-000000000005'

function user(
  partial: Partial<MockUser> & Pick<MockUser, 'id' | 'accountCode' | 'fullName' | 'email'>,
): MockUser {
  return {
    password: 'password',
    emailVerified: true,
    phone: null,
    avatarUrl: null,
    roles: ['MEMBER'],
    gender: null,
    dateOfBirth: null,
    contactAddress: null,
    status: 'ACTIVE',
    lockReason: null,
    lockedAt: null,
    createdAt: iso(Date.now() - 90 * DAY),
    failedLogins: 0,
    loginLockedUntil: null,
    ...partial,
  }
}

const VENUE_SEED: Array<{
  name: string
  address: string
  district: string
  sports: string[]
  cover: string | null
  rating: number
  count: number
  price: number
  location: GeoPoint
  featured: boolean
}> = [
  {
    name: 'Sân cầu lông Thành Công',
    address: '12 Nguyễn Chí Thanh, Đống Đa, Hà Nội',
    district: 'Đống Đa',
    sports: ['sport-badminton'],
    cover: img('photo-1626224583764-f87db24ac4ea'),
    rating: 4.8,
    count: 214,
    price: 80000,
    location: { lat: 21.0245, lng: 105.8095 },
    featured: true,
  },
  {
    name: 'Pickleball Hub Cầu Giấy',
    address: '88 Trần Thái Tông, Cầu Giấy, Hà Nội',
    district: 'Cầu Giấy',
    sports: ['sport-pickleball'],
    cover: img('photo-1693142518820-78d7a05f1546'),
    rating: 4.7,
    count: 96,
    price: 150000,
    location: { lat: 21.0333, lng: 105.7896 },
    featured: true,
  },
  {
    name: 'Sân bóng Mỹ Đình Arena',
    address: '3 Lê Đức Thọ, Nam Từ Liêm, Hà Nội',
    district: 'Nam Từ Liêm',
    sports: ['sport-football-5', 'sport-football-7'],
    cover: img('photo-1575361204480-aadea25e6e68'),
    rating: 4.6,
    count: 342,
    price: 300000,
    location: { lat: 21.0205, lng: 105.7638 },
    featured: true,
  },
  {
    name: 'CLB Cầu lông & Pickleball Hoàng Mai',
    address: '45 Tam Trinh, Hoàng Mai, Hà Nội',
    district: 'Hoàng Mai',
    sports: ['sport-badminton', 'sport-pickleball'],
    cover: null,
    rating: 4.5,
    count: 58,
    price: 90000,
    location: { lat: 20.9876, lng: 105.8623 },
    featured: false,
  },
  {
    name: 'Sân bóng Hồ Tây',
    address: '120 Lạc Long Quân, Tây Hồ, Hà Nội',
    district: 'Tây Hồ',
    sports: ['sport-football-5'],
    cover: img('photo-1529900748604-07564a03e7a6'),
    rating: 4.4,
    count: 127,
    price: 250000,
    location: { lat: 21.0583, lng: 105.8103 },
    featured: true,
  },
  {
    name: 'Nhà thi đấu cầu lông Thanh Xuân',
    address: '214 Nguyễn Trãi, Thanh Xuân, Hà Nội',
    district: 'Thanh Xuân',
    sports: ['sport-badminton'],
    cover: '/images/badminton-hall.jpg',
    rating: 4.6,
    count: 88,
    price: 70000,
    location: { lat: 20.9967, lng: 105.8079 },
    featured: true,
  },
  {
    name: 'Sân pickleball Long Biên',
    address: '27 Nguyễn Văn Cừ, Long Biên, Hà Nội',
    district: 'Long Biên',
    sports: ['sport-pickleball'],
    cover: '/images/pickleball-courts.jpg',
    rating: 4.5,
    count: 41,
    price: 120000,
    location: { lat: 21.0453, lng: 105.8768 },
    featured: true,
  },
  {
    name: 'Sân bóng Kim Liên',
    address: '5 Phạm Ngọc Thạch, Đống Đa, Hà Nội',
    district: 'Đống Đa',
    sports: ['sport-football-5', 'sport-football-7'],
    cover: '/images/hanoi-football-pitch.jpg',
    rating: 4.3,
    count: 156,
    price: 350000,
    location: { lat: 21.0069, lng: 105.8338 },
    featured: false,
  },
  {
    name: 'Sân cầu lông Trần Duy Hưng',
    address: '96 Trần Duy Hưng, Cầu Giấy, Hà Nội',
    district: 'Cầu Giấy',
    sports: ['sport-badminton', 'sport-pickleball'],
    cover: '/images/pickleball-courts.jpg',
    rating: 4.4,
    count: 73,
    price: 85000,
    location: { lat: 21.0108, lng: 105.8003 },
    featured: true,
  },
  {
    name: 'Sân bóng đá Thượng Đình',
    address: '129 Nguyễn Trãi, Thanh Xuân, Hà Nội',
    district: 'Thanh Xuân',
    sports: ['sport-football-7'],
    cover: null,
    rating: 4.2,
    count: 64,
    price: 400000,
    location: { lat: 20.9989, lng: 105.8155 },
    featured: false,
  },
]

const AMENITIES = [
  'Bãi gửi xe máy',
  'Nước uống',
  'Phòng thay đồ',
  'Cho thuê vợt/bóng',
  'Wi-Fi',
  'Đèn chiếu sáng ban đêm',
]

function venueId(index: number) {
  return `0b6f2c1e-1a0e-4f7e-9d7c-${String(index + 1).padStart(12, '0')}`
}

function seedVenuesAndCourts() {
  const venues: MockVenue[] = []
  const courts: MockCourt[] = []
  const priceRules: PriceRule[] = []

  VENUE_SEED.forEach((seed, index) => {
    const id = venueId(index)
    venues.push({
      id,
      ownerId: index === 0 ? DEMO_USER_ID : OWNER2_ID,
      name: seed.name,
      address: seed.address,
      district: seed.district,
      description: `${seed.name} có mặt sân đạt chuẩn thi đấu, ánh sáng đều, mái che chống nắng mưa. Phù hợp chơi giao lưu, tập luyện và tổ chức giải phong trào.`,
      location: seed.location,
      amenities: AMENITIES.slice(0, 3 + (index % 4)),
      imageUrls: seed.cover ? [seed.cover] : [],
      featured: seed.featured,
      payout: {
        bankName: 'MB Bank',
        bankBin: '970422',
        accountNumber: '0123456789',
        accountHolder: 'CONG TY DATSAN DEMO',
      },
      baseRating: seed.rating,
      baseRatingCount: seed.count,
      createdAt: iso(Date.now() - 200 * DAY),
    })

    let courtNo = 0
    seed.sports.forEach((sportId) => {
      const football = sportId.startsWith('sport-football')
      const count = football ? 2 : sportId === 'sport-pickleball' ? 3 : 4
      const close = football ? '23:00' : '22:00'
      for (let i = 0; i < count; i += 1) {
        courtNo += 1
        const courtId = `${id.slice(0, -4)}${String(courtNo).padStart(2, '0')}c${index % 10}`
        courts.push({
          id: courtId,
          venueId: id,
          name: football ? `Sân ${sportId.endsWith('7') ? '7' : '5'} số ${i + 1}` : `Sân ${courtNo}`,
          sportId,
          hidden: false,
          openingHours: [1, 2, 3, 4, 5, 6, 7].map((day) => ({
            dayOfWeek: day,
            openTime: day === 7 && index === 0 ? '07:00' : '06:00',
            closeTime: day === 7 && index === 0 ? '21:00' : close,
            closed: false,
          })),
        })
        const peak = Math.round((seed.price * 1.375) / 1000) * 1000
        priceRules.push(
          {
            id: uid(),
            courtId,
            kind: 'DEFAULT',
            daysOfWeek: null,
            date: null,
            startTime: '05:00',
            endTime: '17:00',
            pricePerHour: seed.price,
          },
          {
            id: uid(),
            courtId,
            kind: 'DEFAULT',
            daysOfWeek: null,
            date: null,
            startTime: '17:00',
            endTime: '24:00',
            pricePerHour: peak,
          },
          {
            id: uid(),
            courtId,
            kind: 'WEEKDAY',
            daysOfWeek: [6, 7],
            date: null,
            startTime: '05:00',
            endTime: '24:00',
            pricePerHour: peak,
          },
          {
            id: uid(),
            courtId,
            kind: 'HOLIDAY',
            daysOfWeek: null,
            date: '2027-01-01',
            startTime: '05:00',
            endTime: '24:00',
            pricePerHour: Math.round((peak * 1.2) / 1000) * 1000,
          },
        )
      }
    })
  })

  return { venues, courts, priceRules }
}

function emptyInvoice(total: number, code: string | null = null, discount = 0): Invoice {
  return {
    subtotalAmount: total + discount,
    discountAmount: discount,
    totalAmount: total,
    currency: 'VND',
    discountCode: code,
  }
}

function seedBooking(
  partial: Partial<MockBooking> & Pick<MockBooking, 'courtId' | 'status' | 'startAt' | 'endAt'>,
): MockBooking {
  const createdAt = partial.createdAt ?? iso(new Date(partial.startAt).getTime() - 2 * DAY)
  return {
    id: uid(),
    bookingCode: `DS${randomCode(6)}`,
    bookingType: 'MEMBER_BOOKING',
    memberId: DEMO_USER_ID,
    guest: null,
    invoice: emptyInvoice(160000),
    note: null,
    createdAt,
    holdExpiresAt: iso(new Date(createdAt).getTime() + 5 * MINUTE),
    graceExpiresAt: iso(new Date(createdAt).getTime() + 5 * MINUTE + 90_000),
    paidAt: null,
    approvalDeadline: null,
    confirmedAt: null,
    cancelledAt: null,
    cancelReason: null,
    actualReceived: 0,
    resultReminded: false,
    history: [{ status: 'HOLD', occurredAt: createdAt, note: null }],
    refundId: null,
    reviewId: null,
    autoPayAt: null,
    paymentRequestCreatedAt: createdAt,
    ...partial,
  }
}

function seed(): MockDb {
  const { venues, courts, priceRules } = seedVenuesAndCourts()
  const users: MockUser[] = [
    user({
      id: DEMO_USER_ID,
      accountCode: 'TK000001',
      fullName: 'Nguyễn Văn Demo',
      email: 'demo@datsan.vn',
      phone: '+84901234567',
      roles: ['MEMBER', 'OWNER', 'ADMIN'],
      gender: 'MALE',
      dateOfBirth: '1998-05-20',
      contactAddress: '12 Nguyễn Chí Thanh, Đống Đa, Hà Nội',
    }),
    user({
      id: MEMBER_ID,
      accountCode: 'TK000002',
      fullName: 'Trần Thị Bình',
      email: 'binh@datsan.vn',
      phone: '+84912345678',
      gender: 'FEMALE',
      dateOfBirth: '2000-09-12',
      contactAddress: 'Cầu Giấy, Hà Nội',
    }),
    user({
      id: UNVERIFIED_ID,
      accountCode: 'TK000003',
      fullName: 'Lê Văn Chưa',
      email: 'chuaxacthuc@datsan.vn',
      emailVerified: false,
      phone: '+84923456789',
    }),
    user({
      id: LOCKED_ID,
      accountCode: 'TK000004',
      fullName: 'Phạm Văn Khóa',
      email: 'bikhoa@datsan.vn',
      phone: '+84934567890',
      status: 'LOCKED',
      lockReason: 'Nhiều lần đặt sân không đến, không thanh toán.',
      lockedAt: iso(Date.now() - 3 * DAY),
    }),
    user({
      id: OWNER2_ID,
      accountCode: 'TK000005',
      fullName: 'Hoàng Minh Chủ',
      email: 'chusan@datsan.vn',
      phone: '+84945678901',
      roles: ['MEMBER', 'OWNER'],
    }),
  ]

  const court = (venueIndex: number, n = 0) => courts.filter((c) => c.venueId === venueId(venueIndex))[n]!.id
  const t = (dayOffset: number, hhmm: string) => iso(vnAt(vnDateOffset(dayOffset), hhmm))
  const nowMs = Date.now()

  const bookings: MockBooking[] = []
  const refunds: MockRefund[] = []

  // --- Đơn của tài khoản demo với tư cách thành viên (ở sân người khác) ---
  bookings.push(
    seedBooking({
      courtId: court(1),
      status: 'CONFIRMED',
      startAt: t(2, '19:00'),
      endAt: t(2, '21:00'),
      invoice: emptyInvoice(412000),
      paidAt: t(-1, '10:00'),
      approvalDeadline: t(0, '10:00'),
      confirmedAt: t(-1, '11:00'),
      actualReceived: 412000,
      history: [
        { status: 'HOLD', occurredAt: t(-1, '09:58'), note: null },
        { status: 'PAID', occurredAt: t(-1, '10:00'), note: null },
        { status: 'CONFIRMED', occurredAt: t(-1, '11:00'), note: null },
      ],
      createdAt: t(-1, '09:58'),
    }),
  )
  const completedId = uid()
  bookings.push(
    seedBooking({
      id: completedId,
      courtId: court(2),
      status: 'COMPLETED',
      startAt: t(-3, '18:00'),
      endAt: t(-3, '19:30'),
      invoice: emptyInvoice(618000),
      paidAt: t(-6, '08:00'),
      confirmedAt: t(-6, '09:00'),
      actualReceived: 618000,
      history: [
        { status: 'HOLD', occurredAt: t(-6, '07:58'), note: null },
        { status: 'PAID', occurredAt: t(-6, '08:00'), note: null },
        { status: 'CONFIRMED', occurredAt: t(-6, '09:00'), note: null },
        { status: 'COMPLETED', occurredAt: t(-3, '20:00'), note: null },
      ],
      createdAt: t(-6, '07:58'),
    }),
  )
  const cancelledId = uid()
  const refundA = uid()
  bookings.push(
    seedBooking({
      id: cancelledId,
      courtId: court(4),
      status: 'CANCELLED',
      startAt: t(3, '07:00'),
      endAt: t(3, '08:30'),
      invoice: emptyInvoice(375000),
      paidAt: t(-2, '15:00'),
      confirmedAt: t(-2, '16:00'),
      cancelledAt: t(-1, '08:00'),
      cancelReason: 'Bận việc đột xuất',
      refundId: refundA,
      actualReceived: 375000,
      history: [
        { status: 'HOLD', occurredAt: t(-2, '14:58'), note: null },
        { status: 'PAID', occurredAt: t(-2, '15:00'), note: null },
        { status: 'CONFIRMED', occurredAt: t(-2, '16:00'), note: null },
        { status: 'CANCELLED', occurredAt: t(-1, '08:00'), note: 'Bận việc đột xuất' },
      ],
      createdAt: t(-2, '14:58'),
    }),
  )
  refunds.push({
    id: refundA,
    bookingId: cancelledId,
    reason: 'MEMBER_CANCELLED',
    amountDue: 375000,
    status: 'OWNER_CONFIRMED',
    dueAt: iso(new Date(t(-1, '08:00')).getTime() + 24 * HOUR),
    ownerConfirmedAt: t(-1, '12:00'),
    memberConfirmedAt: null,
    escalatedAt: null,
    refundedAmount: 375000,
    refundedAt: t(-1, '11:45'),
    transferReference: 'FT26112812345',
    resolution: null,
  })
  bookings.push(
    seedBooking({
      courtId: court(5),
      status: 'EXPIRED',
      startAt: t(1, '06:00'),
      endAt: t(1, '07:00'),
      invoice: emptyInvoice(70000),
      createdAt: t(-1, '20:00'),
      history: [
        { status: 'HOLD', occurredAt: t(-1, '20:00'), note: null },
        { status: 'PAYMENT_GRACE', occurredAt: t(-1, '20:05'), note: null },
        { status: 'EXPIRED', occurredAt: t(-1, '20:06'), note: null },
      ],
    }),
  )

  // --- Đơn tại sân của tài khoản demo (khu vực chủ sân) ---
  bookings.push(
    seedBooking({
      memberId: MEMBER_ID,
      courtId: court(0, 0),
      status: 'PAID',
      startAt: t(1, '18:00'),
      endAt: t(1, '20:00'),
      invoice: emptyInvoice(220000),
      createdAt: iso(nowMs - 3 * HOUR),
      paidAt: iso(nowMs - 3 * HOUR + 2 * MINUTE),
      approvalDeadline: iso(
        Math.min(nowMs - 3 * HOUR + 2 * MINUTE + 24 * HOUR, new Date(t(1, '18:00')).getTime() - 2 * HOUR),
      ),
      actualReceived: 220000,
      history: [
        { status: 'HOLD', occurredAt: iso(nowMs - 3 * HOUR), note: null },
        { status: 'PAID', occurredAt: iso(nowMs - 3 * HOUR + 2 * MINUTE), note: null },
      ],
    }),
    seedBooking({
      memberId: MEMBER_ID,
      courtId: court(0, 1),
      status: 'CONFIRMED',
      startAt: iso(nowMs - 3 * HOUR - (nowMs % (30 * MINUTE))),
      endAt: iso(nowMs - 1 * HOUR - (nowMs % (30 * MINUTE))),
      invoice: emptyInvoice(190000),
      createdAt: iso(nowMs - 3 * DAY),
      paidAt: iso(nowMs - 3 * DAY + MINUTE),
      confirmedAt: iso(nowMs - 3 * DAY + HOUR),
      actualReceived: 190000,
      history: [
        { status: 'HOLD', occurredAt: iso(nowMs - 3 * DAY), note: null },
        { status: 'PAID', occurredAt: iso(nowMs - 3 * DAY + MINUTE), note: null },
        { status: 'CONFIRMED', occurredAt: iso(nowMs - 3 * DAY + HOUR), note: null },
      ],
    }),
    seedBooking({
      memberId: MEMBER_ID,
      courtId: court(0, 2),
      status: 'CONFIRMED',
      startAt: iso(nowMs - 30 * HOUR - (nowMs % (30 * MINUTE))),
      endAt: iso(nowMs - 28 * HOUR - (nowMs % (30 * MINUTE))),
      invoice: emptyInvoice(160000),
      createdAt: iso(nowMs - 5 * DAY),
      paidAt: iso(nowMs - 5 * DAY + MINUTE),
      confirmedAt: iso(nowMs - 5 * DAY + HOUR),
      actualReceived: 160000,
      resultReminded: true,
    }),
    seedBooking({
      memberId: null,
      bookingType: 'OWNER_GUEST_BOOKING',
      guest: { fullName: 'Đỗ Văn Khách', dateOfBirth: '1995-03-02', phone: '+84987654321' },
      courtId: court(0, 3),
      status: 'CONFIRMED',
      startAt: t(1, '19:00'),
      endAt: t(1, '20:30'),
      invoice: emptyInvoice(165000),
      createdAt: t(-1, '09:00'),
      holdExpiresAt: null,
      graceExpiresAt: null,
      paymentRequestCreatedAt: null,
      confirmedAt: t(-1, '09:00'),
      actualReceived: 0,
      history: [{ status: 'CONFIRMED', occurredAt: t(-1, '09:00'), note: 'Đặt hộ khách tại quầy' }],
    }),
  )
  // Lịch sử để có số liệu thống kê / hoa hồng.
  for (let d = 1; d <= 40; d += 1) {
    const status: BookingStatus = d % 9 === 0 ? 'NO_SHOW' : d % 7 === 0 ? 'CANCELLED' : 'COMPLETED'
    const hours = 1 + (d % 3)
    const startHour = 17 + (d % 4)
    const total = hours * (startHour >= 17 ? 110000 : 80000)
    const guestBooking = d % 5 === 0
    bookings.push(
      seedBooking({
        memberId: guestBooking ? null : MEMBER_ID,
        bookingType: guestBooking ? 'OWNER_GUEST_BOOKING' : 'MEMBER_BOOKING',
        guest: guestBooking
          ? { fullName: 'Khách vãng lai', dateOfBirth: '1990-01-01', phone: '+84900000000' }
          : null,
        courtId: court(0, d % 4),
        status,
        startAt: t(-d, `${startHour}:00`),
        endAt: t(-d, `${startHour + hours}:00`),
        invoice: emptyInvoice(total),
        createdAt: t(-d - 2, '10:00'),
        paidAt: guestBooking ? null : t(-d - 2, '10:02'),
        confirmedAt: t(-d - 2, '11:00'),
        cancelledAt: status === 'CANCELLED' ? t(-d - 1, '09:00') : null,
        cancelReason: status === 'CANCELLED' ? 'Đổi kế hoạch' : null,
        actualReceived: status === 'CANCELLED' ? 0 : total,
        resultReminded: true,
      }),
    )
  }

  // Một khoản hoàn chờ chủ sân (demo) xác nhận đã hoàn.
  const pendingRefundBooking = seedBooking({
    memberId: MEMBER_ID,
    courtId: court(0, 1),
    status: 'CANCELLED',
    startAt: t(2, '20:00'),
    endAt: t(2, '21:00'),
    invoice: emptyInvoice(110000),
    createdAt: t(-1, '07:00'),
    paidAt: t(-1, '07:02'),
    confirmedAt: t(-1, '08:00'),
    cancelledAt: iso(nowMs - 2 * HOUR),
    cancelReason: 'Thành viên hủy đơn',
    actualReceived: 110000,
  })
  const refundB = uid()
  pendingRefundBooking.refundId = refundB
  bookings.push(pendingRefundBooking)
  refunds.push({
    id: refundB,
    bookingId: pendingRefundBooking.id,
    reason: 'MEMBER_CANCELLED',
    amountDue: 110000,
    status: 'PENDING',
    dueAt: iso(nowMs - 2 * HOUR + 24 * HOUR),
    ownerConfirmedAt: null,
    memberConfirmedAt: null,
    escalatedAt: null,
    refundedAmount: null,
    refundedAt: null,
    transferReference: null,
    resolution: null,
  })

  // Một khoản hoàn quá hạn ở sân khác → quản trị viên xử lý.
  const escalatedBooking = seedBooking({
    memberId: MEMBER_ID,
    courtId: court(2),
    status: 'CANCELLED',
    startAt: t(1, '17:00'),
    endAt: t(1, '18:00'),
    invoice: emptyInvoice(300000),
    createdAt: t(-3, '09:00'),
    paidAt: t(-3, '09:02'),
    cancelledAt: t(-3, '12:00'),
    cancelReason: 'Sân bảo trì đột xuất',
    actualReceived: 300000,
  })
  const refundC = uid()
  escalatedBooking.refundId = refundC
  bookings.push(escalatedBooking)
  refunds.push({
    id: refundC,
    bookingId: escalatedBooking.id,
    reason: 'OWNER_CANCELLED',
    amountDue: 300000,
    status: 'PENDING',
    dueAt: t(-2, '00:00'),
    ownerConfirmedAt: null,
    memberConfirmedAt: null,
    escalatedAt: t(-2, '00:05'),
    refundedAmount: null,
    refundedAt: null,
    transferReference: null,
    resolution: null,
  })

  const reviews: MockReview[] = [
    {
      id: uid(),
      bookingId: uid(),
      venueId: venueId(0),
      authorId: MEMBER_ID,
      rating: 5,
      content: 'Sân sạch, thảm tốt, chủ sân nhiệt tình. Giờ cao điểm hơi đông nhưng đặt trước là có sân.',
      imageUrls: [],
      createdAt: iso(nowMs - 4 * DAY),
      updatedAt: null,
    },
    {
      id: uid(),
      bookingId: uid(),
      venueId: venueId(0),
      authorId: OWNER2_ID,
      rating: 4,
      content: 'Ánh sáng ổn, gửi xe tiện. Nước uống hơi đắt.',
      imageUrls: [],
      createdAt: iso(nowMs - 12 * DAY),
      updatedAt: null,
    },
  ]

  return {
    version: DB_VERSION,
    users,
    sports: SPORTS,
    venues,
    courts,
    priceRules,
    blocks: [
      {
        id: uid(),
        courtId: court(0, 3),
        startAt: t(2, '06:00'),
        endAt: t(2, '09:00'),
        reason: 'Thay thảm sân',
      },
    ],
    bookings,
    refunds,
    reviews,
    notifications: [
      {
        id: uid(),
        userId: DEMO_USER_ID,
        type: 'REFUND_UPDATED',
        title: 'Chủ sân đã hoàn tiền',
        body: 'Chủ sân đã chuyển hoàn 375.000 ₫. Hãy kiểm tra tài khoản và xác nhận đã nhận.',
        link: `/me/bookings/${cancelledId}`,
        read: false,
        createdAt: t(-1, '12:00'),
      },
      {
        id: uid(),
        userId: DEMO_USER_ID,
        type: 'BOOKING_PENDING_APPROVAL',
        title: 'Có đơn chờ duyệt',
        body: 'Trần Thị Bình đã thanh toán đơn tại Sân 1. Hãy duyệt trước hạn.',
        link: '/owner/bookings',
        read: false,
        createdAt: iso(nowMs - 3 * HOUR + 2 * MINUTE),
      },
      {
        id: uid(),
        userId: DEMO_USER_ID,
        type: 'BOOKING_CONFIRMED',
        title: 'Đơn đã được xác nhận',
        body: 'Chủ sân đã xác nhận đơn của bạn tại Pickleball Hub Cầu Giấy.',
        link: null,
        read: true,
        createdAt: t(-1, '11:00'),
      },
    ],
    uploads: [],
    applications: [
      {
        id: uid(),
        applicantId: DEMO_USER_ID,
        status: 'APPROVED',
        data: applicationData('Sân cầu lông Thành Công', '12 Nguyễn Chí Thanh, Đống Đa, Hà Nội'),
        documents: [],
        submittedAt: iso(nowMs - 120 * DAY),
        decidedAt: iso(nowMs - 118 * DAY),
        rejectionReason: null,
      },
      {
        id: uid(),
        applicantId: MEMBER_ID,
        status: 'PENDING',
        data: applicationData('Sân pickleball Bình An', '18 Hoàng Quốc Việt, Cầu Giấy, Hà Nội'),
        documents: [],
        submittedAt: iso(nowMs - 5 * HOUR),
        decidedAt: null,
        rejectionReason: null,
      },
    ],
    discountCodes: [
      {
        id: uid(),
        venueId: venueId(0),
        code: 'GIAM10',
        courtIds: courts.filter((c) => c.venueId === venueId(0)).map((c) => c.id),
        validFrom: vnDateOffset(-10),
        validTo: vnDateOffset(60),
        percentOff: 10,
        status: 'APPROVED',
        rejectionReason: null,
        usedBy: [],
        createdAt: iso(nowMs - 12 * DAY),
      },
      {
        id: uid(),
        venueId: venueId(0),
        code: 'CUOITUAN20',
        courtIds: [court(0, 0)],
        validFrom: vnDateOffset(0),
        validTo: vnDateOffset(30),
        percentOff: 20,
        status: 'PENDING',
        rejectionReason: null,
        usedBy: [],
        createdAt: iso(nowMs - DAY),
      },
    ],
    announcements: [
      {
        id: uid(),
        venueId: venueId(0),
        title: 'Giảm 10% khung sáng các ngày trong tuần',
        content:
          'Nhập mã GIAM10 khi đặt sân để được giảm 10% tổng hóa đơn. Áp dụng tất cả sân con đến hết tháng sau.',
        imageUrls: ['/images/badminton-hall.jpg'],
        status: 'APPROVED',
        rejectionReason: null,
        createdAt: iso(nowMs - 12 * DAY),
        approvedAt: iso(nowMs - 11 * DAY),
      },
      {
        id: uid(),
        venueId: venueId(0),
        title: 'Bảo trì Sân 4 sáng ngày kia',
        content: 'Sân 4 tạm dừng từ 6:00 đến 9:00 để thay thảm. Các sân còn lại hoạt động bình thường.',
        imageUrls: [],
        status: 'APPROVED',
        rejectionReason: null,
        createdAt: iso(nowMs - DAY),
        approvedAt: iso(nowMs - DAY + HOUR),
      },
      {
        id: uid(),
        venueId: venueId(2),
        title: 'Giải bóng đá phong trào tháng 12',
        content: 'Mỹ Đình Arena mở đăng ký giải 7 người cho đội phong trào. Liên hệ quầy để biết chi tiết.',
        imageUrls: ['/images/hanoi-football-pitch.jpg'],
        status: 'APPROVED',
        rejectionReason: null,
        createdAt: iso(nowMs - 4 * DAY),
        approvedAt: iso(nowMs - 3 * DAY),
      },
      {
        id: uid(),
        venueId: venueId(0),
        title: 'Khai trương khu gửi xe mới',
        content: 'Khu gửi xe ô tô mới phía sau nhà thi đấu.',
        imageUrls: [],
        status: 'PENDING',
        rejectionReason: null,
        createdAt: iso(nowMs - 2 * HOUR),
        approvedAt: null,
      },
    ],
    blacklist: [
      {
        id: uid(),
        venueId: venueId(0),
        memberId: LOCKED_ID,
        relatedBookingCode: 'DS7K9M2Q',
        debtAmount: 165000,
        reason: 'Hai lần đặt hộ qua điện thoại nhưng không đến, chưa thanh toán.',
        createdAt: iso(nowMs - 20 * DAY),
        removedAt: null,
      },
    ],
    reports: [
      {
        id: uid(),
        reporterId: MEMBER_ID,
        title: 'Sân không đúng mô tả',
        content: 'Sân ghi có phòng thay đồ nhưng khi đến thì đang sửa chữa, không dùng được.',
        relatedBookingId: null,
        attachmentIds: [],
        status: 'OPEN',
        createdAt: iso(nowMs - DAY),
        resolution: null,
      },
    ],
    statements: [1, 2].map((back) => {
      const month = new Date(nowMs + 7 * HOUR)
      month.setUTCDate(1)
      month.setUTCMonth(month.getUTCMonth() - back)
      const key = month.toISOString().slice(0, 7)
      const received = 3_200_000 + back * 410_000
      return {
        id: uid(),
        venueId: venueId(0),
        month: key,
        totalReceived: received,
        commissionAmount: Math.round(received * 0.3),
        status: back === 2 ? 'CONFIRMED' : 'ISSUED',
        issuedAt: iso(nowMs - (back * 30 - 25) * DAY),
        dueAt: iso(nowMs - (back * 30 - 40) * DAY),
        remittance:
          back === 2
            ? {
                amount: Math.round(received * 0.3),
                remittedAt: iso(nowMs - 40 * DAY),
                transferReference: 'FT2610HOAHONG',
              }
            : null,
      } satisfies MockStatement
    }),
    tokens: [],
    settings: { autoPay: true, autoPaySeconds: 20 },
  }
}

function applicationData(name: string, address: string): MockApplication['data'] {
  return {
    dateOfBirth: '1990-01-01',
    nationalId: '001090000000',
    nationalIdIssueDate: '2021-06-01',
    permanentAddress: address,
    phone: '+84912345678',
    businessName: `Hộ kinh doanh ${name}`,
    registeredAddress: address,
    businessSector: 'Kinh doanh sân thể thao',
    businessCapital: 500_000_000,
    employeeCount: 4,
    establishmentSubject: 'Cá nhân',
    proposedVenueName: name,
    proposedVenueAddress: address,
    sportIds: ['sport-pickleball'],
    proposedAreaM2: 900,
    proposedCourtCount: 3,
    openingHours: '06:00–22:00 hằng ngày',
    facilityDescription: 'Sân có mái che, đèn LED, bãi gửi xe máy.',
    bankName: 'Vietcombank',
    bankAccountNumber: '0011001234567',
    bankAccountHolder: 'TRAN THI BINH',
  }
}

/* ---------------- Lưu / tải ---------------- */

function load(): MockDb {
  try {
    const raw = sessionStorage.getItem(STORAGE_KEY)
    if (raw) {
      const parsed = JSON.parse(raw) as MockDb
      if (parsed.version === DB_VERSION) return parsed
    }
  } catch {
    // dữ liệu hỏng → tạo lại
  }
  return seed()
}

export const db: MockDb = load()

export function persist() {
  try {
    sessionStorage.setItem(STORAGE_KEY, JSON.stringify(db))
  } catch {
    // vượt dung lượng (ảnh lớn) — bỏ qua, dữ liệu vẫn còn trong bộ nhớ
  }
}

/** Xóa toàn bộ dữ liệu demo và tạo lại từ đầu. */
export function resetDb() {
  const fresh = seed()
  Object.assign(db, fresh)
  persist()
}
