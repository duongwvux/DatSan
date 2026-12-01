import { z } from 'zod'
import { dateOfBirthSchema, fullNameSchema, passwordSchema, phoneSchema } from '@/entities/session'

/** Q03: họ tên, giới tính, ngày sinh, địa chỉ liên hệ, email, SĐT, mật khẩu. Không thu CCCD. */
export const registerSchema = z
  .object({
    fullName: fullNameSchema,
    gender: z.enum(['MALE', 'FEMALE', 'OTHER'], { message: 'Vui lòng chọn giới tính' }),
    dateOfBirth: dateOfBirthSchema,
    contactAddress: z.string().trim().min(1, 'Vui lòng nhập địa chỉ liên hệ').max(255, 'Địa chỉ quá dài'),
    email: z.string().trim().min(1, 'Vui lòng nhập email').pipe(z.email('Email không hợp lệ')),
    phone: phoneSchema,
    password: passwordSchema,
    confirmPassword: z.string().min(1, 'Vui lòng nhập lại mật khẩu'),
  })
  .refine((values) => values.password === values.confirmPassword, {
    path: ['confirmPassword'],
    message: 'Mật khẩu nhập lại không khớp',
  })

export type RegisterValues = z.input<typeof registerSchema>
