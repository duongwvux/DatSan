import { ApiError } from '@/shared/api'

/** Thông điệp lỗi khi chủ sân xử lý đơn (use-case-api.md mục 4.4, 8). */
export function ownerActionErrorMessage(error: unknown) {
  if (!(error instanceof ApiError)) return 'Thao tác không thành công. Vui lòng thử lại.'
  switch (error.code) {
    case 'CONFIRMED_QUOTA_EXCEEDED':
      return 'Thành viên đã có 2 đơn được xác nhận trong ngày tạo đơn này nên không duyệt thêm được. Bạn có thể từ chối đơn (hoàn 100%) hoặc để đơn tự hủy khi tới hạn duyệt.'
    case 'APPROVAL_DEADLINE_PASSED':
      return 'Đã quá hạn duyệt. Đơn sẽ tự hủy và hoàn tiền cho thành viên.'
    case 'RESULT_WINDOW_CLOSED':
      return 'Chỉ chốt kết quả trong 24 giờ kể từ giờ kết thúc.'
    case 'GUEST_BOOKING_ALREADY_STARTED':
      return 'Đơn đặt hộ đã tới giờ chơi nên không hủy được.'
    case 'REFUND_AMOUNT_MISMATCH':
      return 'Số tiền đã hoàn phải bằng đúng số tiền cần hoàn.'
    case 'BOOKING_INVALID_STATE':
      return 'Trạng thái đơn vừa thay đổi. Danh sách đã được tải lại.'
    case 'BOOKING_SLOT_TAKEN':
      return 'Khung giờ vừa có người đặt. Hãy chọn khung khác.'
    case 'COURT_UNAVAILABLE':
      return 'Sân con đang tạm khóa trong khung giờ này.'
    case 'IDEMPOTENCY_KEY_REUSED':
    case 'REQUEST_IN_PROGRESS':
      return 'Yêu cầu đang được xử lý, vui lòng đợi.'
    default:
      return error.fieldErrors[0]?.message ?? error.message
  }
}
