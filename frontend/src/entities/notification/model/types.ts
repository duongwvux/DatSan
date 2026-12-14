import type { IsoDateTime, PageResponse, Uuid } from '@/shared/api'

export type NotificationType =
  | 'BOOKING_PAID'
  | 'BOOKING_CONFIRMED'
  | 'BOOKING_REJECTED'
  | 'BOOKING_CANCELLED'
  | 'BOOKING_EXPIRED'
  | 'BOOKING_PENDING_APPROVAL'
  | 'BOOKING_RESULT_REMINDER'
  | 'REVIEW_CREATED'
  | 'REFUND_UPDATED'
  | 'REFUND_ESCALATED'
  | 'OWNER_APPLICATION_DECIDED'
  | 'CONTENT_DECIDED'
  | 'SYSTEM'

export interface AppNotification {
  id: Uuid
  type: NotificationType
  title: string
  body: string
  /** Đường dẫn trong app để mở khi bấm (ví dụ `/me/bookings/{id}`); null nếu không có. */
  link: string | null
  read: boolean
  createdAt: IsoDateTime
}

/** GET /notifications: dạng phân trang, kèm số chưa đọc để hiện trên chuông. */
export interface NotificationPage extends PageResponse<AppNotification> {
  unreadCount: number
}
