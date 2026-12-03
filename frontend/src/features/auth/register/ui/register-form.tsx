import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation } from '@tanstack/react-query'
import { Loader2 } from 'lucide-react'
import { useForm } from 'react-hook-form'
import { GENDER_LABEL, type Gender } from '@/entities/session'
import { ApiError } from '@/shared/api'
import { applyServerFieldErrors } from '@/shared/lib'
import { Button, FormAlert, FormField, Input, NativeSelect } from '@/shared/ui'
import { register } from '../api/register'
import { registerSchema, type RegisterValues } from '../model/register-schema'

const FIELDS = ['fullName', 'gender', 'dateOfBirth', 'contactAddress', 'email', 'phone', 'password'] as const

/** UC-02 / F01 — đăng ký bằng email. Tài khoản mới chưa xác thực email, chưa có phiên (Q01). */
export function RegisterForm({ onSuccess }: { onSuccess: (email: string) => void }) {
  const form = useForm<RegisterValues>({
    resolver: zodResolver(registerSchema),
    defaultValues: {
      fullName: '',
      gender: undefined,
      dateOfBirth: '',
      contactAddress: '',
      email: '',
      phone: '',
      password: '',
      confirmPassword: '',
    },
  })
  const { errors } = form.formState

  const mutation = useMutation({
    mutationFn: (values: RegisterValues) =>
      register({
        fullName: values.fullName.trim(),
        gender: values.gender as Gender,
        dateOfBirth: values.dateOfBirth,
        contactAddress: values.contactAddress.trim(),
        email: values.email.trim(),
        phone: values.phone.trim(),
        password: values.password,
      }),
    onSuccess: (data) => onSuccess(data.email),
    onError: (error) => {
      if (error instanceof ApiError && error.is('EMAIL_ALREADY_EXISTS')) {
        form.setError('email', { message: 'Email này đã có tài khoản. Hãy đăng nhập.' })
        return
      }
      if (error instanceof ApiError && error.is('PHONE_ALREADY_EXISTS')) {
        form.setError('phone', { message: 'Số điện thoại này đã có tài khoản.' })
        return
      }
      if (applyServerFieldErrors(error, form.setError, FIELDS)) return
      form.setError('root', { message: error.message })
    },
  })

  return (
    <form onSubmit={form.handleSubmit((values) => mutation.mutate(values))} className="space-y-4" noValidate>
      <FormField label="Họ và tên" htmlFor="fullName" error={errors.fullName?.message} required>
        <Input
          id="fullName"
          autoComplete="name"
          aria-invalid={!!errors.fullName}
          {...form.register('fullName')}
        />
      </FormField>
      <div className="grid gap-4 sm:grid-cols-2">
        <FormField label="Giới tính" htmlFor="gender" error={errors.gender?.message} required>
          <NativeSelect
            id="gender"
            aria-invalid={!!errors.gender}
            defaultValue=""
            {...form.register('gender')}
          >
            <option value="" disabled>
              Chọn giới tính
            </option>
            {(Object.keys(GENDER_LABEL) as Gender[]).map((gender) => (
              <option key={gender} value={gender}>
                {GENDER_LABEL[gender]}
              </option>
            ))}
          </NativeSelect>
        </FormField>
        <FormField label="Ngày sinh" htmlFor="dateOfBirth" error={errors.dateOfBirth?.message} required>
          <Input
            id="dateOfBirth"
            type="date"
            aria-invalid={!!errors.dateOfBirth}
            {...form.register('dateOfBirth')}
          />
        </FormField>
      </div>
      <FormField
        label="Địa chỉ liên hệ"
        htmlFor="contactAddress"
        error={errors.contactAddress?.message}
        required
      >
        <Input
          id="contactAddress"
          autoComplete="street-address"
          aria-invalid={!!errors.contactAddress}
          {...form.register('contactAddress')}
        />
      </FormField>
      <div className="grid gap-4 sm:grid-cols-2">
        <FormField label="Email" htmlFor="email" error={errors.email?.message} required>
          <Input
            id="email"
            type="email"
            autoComplete="email"
            aria-invalid={!!errors.email}
            {...form.register('email')}
          />
        </FormField>
        <FormField label="Số điện thoại" htmlFor="phone" error={errors.phone?.message} required>
          <Input
            id="phone"
            type="tel"
            autoComplete="tel"
            aria-invalid={!!errors.phone}
            {...form.register('phone')}
          />
        </FormField>
      </div>
      <div className="grid gap-4 sm:grid-cols-2">
        <FormField
          label="Mật khẩu"
          htmlFor="password"
          error={errors.password?.message}
          hint="Tối thiểu 8 ký tự"
          required
        >
          <Input
            id="password"
            type="password"
            autoComplete="new-password"
            aria-invalid={!!errors.password}
            {...form.register('password')}
          />
        </FormField>
        <FormField
          label="Nhập lại mật khẩu"
          htmlFor="confirmPassword"
          error={errors.confirmPassword?.message}
          required
        >
          <Input
            id="confirmPassword"
            type="password"
            autoComplete="new-password"
            aria-invalid={!!errors.confirmPassword}
            {...form.register('confirmPassword')}
          />
        </FormField>
      </div>
      {errors.root && <FormAlert>{errors.root.message}</FormAlert>}
      <Button type="submit" size="lg" className="w-full" disabled={mutation.isPending}>
        {mutation.isPending && <Loader2 className="animate-spin" />}
        Tạo tài khoản
      </Button>
    </form>
  )
}
