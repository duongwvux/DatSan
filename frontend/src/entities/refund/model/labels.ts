import type { RefundReason, RefundStatus } from './types'

export const REFUND_STATUS_LABEL: Record<RefundStatus, string> = {
  PENDING: 'Chờ chủ sân hoàn',
  OWNER_CONFIRMED: 'Chủ sân đã hoàn, chờ xác nhận',
  COMPLETED: 'Đã hoàn xong',
}

export const REFUND_REASON_LABEL: Record<RefundReason, string> = {
  MEMBER_CANCELLED: 'Thành viên hủy đơn',
  OWNER_REJECTED: 'Chủ sân từ chối đơn',
  OWNER_CANCELLED: 'Chủ sân hủy đơn',
  APPROVAL_TIMEOUT: 'Quá hạn duyệt',
}
