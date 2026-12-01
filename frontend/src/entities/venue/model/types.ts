import type { IsoDateTime, Money, PageParams, Uuid } from '@/shared/api'

export interface GeoPoint {
  lat: number
  lng: number
}

export interface SportRef {
  id: Uuid
  name: string
}

/** VenueSummaryResponse cho GET /venues (TV1). */
export interface VenueSummary {
  id: Uuid
  name: string
  address: string
  district: string
  sports: SportRef[]
  coverImageUrl: string | null
  ratingAverage: number | null
  ratingCount: number
  minPricePerHour: Money
  location: GeoPoint | null
  featured: boolean
  /** Chỉ có khi request gửi kèm vị trí người dùng. */
  distanceKm: number | null
}

/** Giờ mở cửa theo thứ: 1 = Thứ Hai … 7 = Chủ nhật. */
export interface OpeningHour {
  dayOfWeek: number
  openTime: string
  closeTime: string
  closed: boolean
}

export interface VenueCourt {
  id: Uuid
  name: string
  sportId: Uuid
  sportName: string
  openingHours: OpeningHour[]
}

/** Một dòng bảng giá công khai (đã gộp theo loại ngày). */
export interface PriceTableRow {
  courtName: string
  label: string
  startTime: string
  endTime: string
  pricePerHour: Money
}

/** VenueDetailResponse cho GET /venues/{id}. Không có lịch trống (Q09). */
export interface VenueDetail extends VenueSummary {
  description: string
  imageUrls: string[]
  amenities: string[]
  courts: VenueCourt[]
  priceTable: PriceTableRow[]
  owner: { fullName: string; phone: string | null }
  createdAt: IsoDateTime
}

export type VenueSort = 'ratingAverage,desc' | 'minPricePerHour,asc' | 'minPricePerHour,desc' | 'distance,asc'

/** Q21. */
export interface VenueSearchParams extends Omit<PageParams, 'sort'> {
  q?: string
  sportId?: Uuid
  district?: string
  minPrice?: number
  maxPrice?: number
  minRating?: number
  featured?: boolean
  sort?: VenueSort
  lat?: number
  lng?: number
}

/* ---------- Khu vực chủ sân ---------- */

export interface PayoutAccount {
  bankName: string
  /** Chỉ hiện 4 số cuối (mục 7: DTO không trả số tài khoản đầy đủ). */
  accountNumberMasked: string
  accountHolder: string
}

export interface OwnerVenue {
  id: Uuid
  name: string
  address: string
  district: string
  description: string
  location: GeoPoint | null
  amenities: string[]
  images: Array<{ id: Uuid; url: string }>
  payoutAccount: PayoutAccount | null
}

export interface UpdateOwnerVenueRequest {
  name?: string
  address?: string
  district?: string
  description?: string
  location?: GeoPoint | null
  amenities?: string[]
  imageUploadIds?: Uuid[]
}

export interface UpdatePayoutAccountRequest {
  bankName: string
  accountNumber: string
  accountHolder: string
}
