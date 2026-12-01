import { z } from 'zod'

/** Kiểm tra dữ liệu tài khoản dùng chung cho đăng ký, sửa hồ sơ, đổi mật khẩu, hồ sơ chủ sân. */

/** Mật khẩu 8–72 byte UTF-8 (use-case-api.md mục 7). */
export const passwordSchema = z
  .string()
  .min(8, 'Mật khẩu tối thiểu 8 ký tự')
  .refine((value) => new TextEncoder().encode(value).length <= 72, 'Mật khẩu quá dài (tối đa 72 byte)')

/** Số điện thoại Việt Nam: 0xxxxxxxxx hoặc +84xxxxxxxxx. */
export const phoneSchema = z
  .string()
  .trim()
  .min(1, 'Vui lòng nhập số điện thoại')
  .regex(/^(0|\+84)\d{9}$/, 'Số điện thoại không hợp lệ')

export const fullNameSchema = z
  .string()
  .trim()
  .min(2, 'Họ tên tối thiểu 2 ký tự')
  .max(100, 'Họ tên tối đa 100 ký tự')

/** Ngày sinh: không ở tương lai, tuổi từ 10 trở lên. */
export const dateOfBirthSchema = z
  .string()
  .min(1, 'Vui lòng chọn ngày sinh')
  .refine((value) => {
    const date = new Date(`${value}T00:00:00`)
    if (Number.isNaN(date.getTime())) return false
    const tenYearsAgo = new Date()
    tenYearsAgo.setFullYear(tenYearsAgo.getFullYear() - 10)
    return date <= tenYearsAgo
  }, 'Ngày sinh không hợp lệ')
