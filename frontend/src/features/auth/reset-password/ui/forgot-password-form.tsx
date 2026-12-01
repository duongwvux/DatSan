import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation } from '@tanstack/react-query'
import { Loader2, MailCheck } from 'lucide-react'
import { useForm } from 'react-hook-form'
import { z } from 'zod'
import { sessionApi } from '@/entities/session'
import { errorMessage } from '@/shared/api'
import { Button, FormAlert, FormField, Input } from '@/shared/ui'

const schema = z.object({
  email: z.string().trim().min(1, 'Vui lòng nhập email').pipe(z.email('Email không hợp lệ')),
})

/** POST /auth/password-reset-requests — trả cùng một thông báo dù email có tồn tại hay không (mục 5.1). */
export function ForgotPasswordForm() {
  const form = useForm<z.input<typeof schema>>({
    resolver: zodResolver(schema),
    defaultValues: { email: '' },
  })
  const request = useMutation({
    mutationFn: (email: string) => sessionApi.requestPasswordReset(email.trim().toLowerCase()),
    onError: (error) => form.setError('root', { message: errorMessage(error) }),
  })

  if (request.isSuccess) {
    return (
      <div className="space-y-3 rounded-md border bg-card p-5">
        <MailCheck className="size-6 text-court-green" />
        <p className="font-medium">Kiểm tra hộp thư của bạn</p>
        <p className="text-sm text-muted-foreground">
          Nếu email đã đăng ký tài khoản, chúng tôi đã gửi link đặt lại mật khẩu. Link chỉ dùng được một lần.
        </p>
      </div>
    )
  }

  const { errors } = form.formState
  return (
    <form onSubmit={form.handleSubmit(({ email }) => request.mutate(email))} className="space-y-4" noValidate>
      <FormField label="Email" htmlFor="forgot-email" error={errors.email?.message}>
        <Input id="forgot-email" type="email" autoComplete="email" {...form.register('email')} />
      </FormField>
      {errors.root && <FormAlert>{errors.root.message}</FormAlert>}
      <Button type="submit" size="lg" className="w-full" disabled={request.isPending}>
        {request.isPending && <Loader2 className="animate-spin" />}
        Gửi link đặt lại mật khẩu
      </Button>
    </form>
  )
}
