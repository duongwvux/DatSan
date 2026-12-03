import { z } from 'zod'
import { dateOfBirthSchema, fullNameSchema } from '@/entities/session'
import { newPasswordSchema } from '@/shared/lib'

/** Khớp PhoneNormalizer ở backend: số di động VN, chấp nhận 0xxx, 84xxx, +84xxx và dấu cách/chấm/gạch. */
const VN_MOBILE = /^(?:0|\+?84)\d{9}$/

/** Q03: họ tên, giới tính, ngày sinh, địa chỉ liên hệ, email, SĐT, mật khẩu. Không thu CCCD. */
export const registerSchema = z
  .object({
    fullName: fullNameSchema,
    gender: z.enum(['MALE', 'FEMALE', 'OTHER'], { message: 'Vui lòng chọn giới tính' }),
    dateOfBirth: dateOfBirthSchema,
    contactAddress: z.string().trim().min(1, 'Vui lòng nhập địa chỉ liên hệ').max(255, 'Địa chỉ quá dài'),
    email: z
      .string()
      .trim()
      .min(1, 'Vui lòng nhập email')
      .max(254, 'Email quá dài')
      .pipe(z.email('Email không hợp lệ')),
    phone: z
      .string()
      .trim()
      .min(1, 'Vui lòng nhập số điện thoại')
      .refine((value) => VN_MOBILE.test(value.replace(/[\s.\-()]/g, '')), {
        message: 'Số điện thoại không hợp lệ',
      }),
    password: newPasswordSchema,
    confirmPassword: z.string().min(1, 'Vui lòng nhập lại mật khẩu'),
  })
  .refine((values) => values.password === values.confirmPassword, {
    path: ['confirmPassword'],
    message: 'Mật khẩu nhập lại không khớp',
  })

export type RegisterValues = z.input<typeof registerSchema>
