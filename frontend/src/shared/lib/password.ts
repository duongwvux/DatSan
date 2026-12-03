import { z } from 'zod'

/** Khớp PasswordPolicy ở backend: tối thiểu 8 ký tự, tối đa 72 byte UTF-8 (giới hạn của BCrypt). */
export const PASSWORD_MIN_CHARACTERS = 8
export const PASSWORD_MAX_BYTES = 72

const characterCount = (value: string) => Array.from(value).length
const byteLength = (value: string) => new TextEncoder().encode(value).length

/** Không trim: dấu cách đầu/cuối là một phần của mật khẩu, giống backend. */
export const newPasswordSchema = z
  .string()
  .min(1, 'Vui lòng nhập mật khẩu')
  .refine((value) => characterCount(value) >= PASSWORD_MIN_CHARACTERS, {
    message: `Mật khẩu cần ít nhất ${PASSWORD_MIN_CHARACTERS} ký tự`,
  })
  .refine((value) => byteLength(value) <= PASSWORD_MAX_BYTES, {
    message: 'Mật khẩu quá dài, hãy dùng mật khẩu ngắn hơn',
  })
