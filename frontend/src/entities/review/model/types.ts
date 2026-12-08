import type { IsoDateTime, Uuid } from '@/shared/api'

export interface Review {
  id: Uuid
  bookingId: Uuid
  venueId: Uuid
  authorName: string
  courtName: string
  rating: number
  content: string
  /** Backend chưa có API tải tệp nên hiện luôn rỗng. */
  imageUrls: string[]
  createdAt: IsoDateTime
  updatedAt: IsoDateTime | null
  editableUntil: IsoDateTime
}

/** CreateReviewRequest — rating 1–5, nội dung tối đa 2000 ký tự, tối đa 5 ảnh. */
export interface ReviewRequest {
  rating: number
  content: string
  imageUploadIds?: Uuid[]
}
