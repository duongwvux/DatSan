import { ApiError } from '@/shared/api'

/** Thông điệp cho các lỗi khi báo giá / tạo đơn (use-case-api.md mục 8). Rẽ nhánh theo `code`. */
export function createBookingErrorMessage(error: unknown): {
  title: string
  message: string
  field?: 'discountCode'
} {
  if (!(error instanceof ApiError))
    return { title: 'Chưa tạo được đơn', message: 'Đã có lỗi xảy ra. Vui lòng thử lại.' }
  const fieldCode = error.fieldErrors[0]?.code
  switch (fieldCode ?? error.code) {
    case 'BOOKING_SLOT_TAKEN':
      return {
        title: 'Khung giờ vừa có người đặt',
        message: 'Rất tiếc, người khác vừa giữ khung giờ này. Hãy chọn khung giờ khác.',
      }
    case 'COURT_UNAVAILABLE':
      return {
        title: 'Sân tạm ngưng nhận đặt',
        message: 'Sân con này đang tạm khóa hoặc ngừng hoạt động trong khung giờ đã chọn.',
      }
    case 'MEMBER_BLACKLISTED':
      return {
        title: 'Không thể đặt tại sân này',
        message: 'Tài khoản của bạn đang bị hạn chế đặt sân tại địa điểm này. Vui lòng liên hệ chủ sân.',
      }
    case 'DISCOUNT_CODE_INVALID':
      return {
        title: 'Mã giảm giá không dùng được',
        message: 'Mã không đúng, đã hết hạn, không áp dụng cho sân này hoặc bạn đã dùng.',
        field: 'discountCode',
      }
    case 'EMAIL_NOT_VERIFIED':
      return { title: 'Chưa xác thực email', message: 'Hãy mở link xác thực trong email trước khi đặt sân.' }
    case 'INVALID_DURATION':
      return { title: 'Thời lượng không hợp lệ', message: 'Mỗi đơn từ 1 đến 4 tiếng, theo bước 30 phút.' }
    case 'BOOKING_WINDOW_INVALID':
      return {
        title: 'Ngoài thời gian cho phép đặt',
        message: 'Chỉ đặt trước giờ chơi từ 3 giờ đến 30 ngày.',
      }
    case 'OUTSIDE_OPENING_HOURS':
      return { title: 'Ngoài giờ mở cửa', message: 'Khung giờ đã chọn nằm ngoài giờ mở cửa của sân.' }
    case 'REQUEST_IN_PROGRESS':
      return { title: 'Đang xử lý', message: 'Yêu cầu trước đó đang được xử lý, vui lòng đợi giây lát.' }
    default:
      return { title: 'Chưa tạo được đơn', message: error.message }
  }
}
