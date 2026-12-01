import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation } from '@tanstack/react-query'
import { Loader2 } from 'lucide-react'
import { useForm } from 'react-hook-form'
import { z } from 'zod'
import { passwordSchema, sessionApi } from '@/entities/session'
import { errorMessage } from '@/shared/api'
import { Button, FormAlert, FormField, Input } from '@/shared/ui'

const schema = z
  .object({ newPassword: passwordSchema, confirmPassword: z.string().min(1, 'Vui lòng nhập lại mật khẩu') })
  .refine((values) => values.newPassword === values.confirmPassword, {
    path: ['confirmPassword'],
    message: 'Mật khẩu nhập lại không khớp',
  })

/** POST /auth/password-resets với token từ link trong email. */
export function ResetPasswordForm({ token, onDone }: { token: string; onDone: () => void }) {
  const form = useForm<z.input<typeof schema>>({
    resolver: zodResolver(schema),
    defaultValues: { newPassword: '', confirmPassword: '' },
  })
  const reset = useMutation({
    mutationFn: (newPassword: string) => sessionApi.resetPassword({ token, newPassword }),
    onSuccess: onDone,
    onError: (error) =>
      form.setError('root', {
        message: errorMessage(error, 'Link không hợp lệ hoặc đã hết hạn. Hãy yêu cầu link mới.'),
      }),
  })
  const { errors } = form.formState

  return (
    <form
      onSubmit={form.handleSubmit((values) => reset.mutate(values.newPassword))}
      className="space-y-4"
      noValidate
    >
      <FormField
        label="Mật khẩu mới"
        htmlFor="newPassword"
        error={errors.newPassword?.message}
        hint="Tối thiểu 8 ký tự"
      >
        <Input
          id="newPassword"
          type="password"
          autoComplete="new-password"
          {...form.register('newPassword')}
        />
      </FormField>
      <FormField
        label="Nhập lại mật khẩu mới"
        htmlFor="confirmNewPassword"
        error={errors.confirmPassword?.message}
      >
        <Input
          id="confirmNewPassword"
          type="password"
          autoComplete="new-password"
          {...form.register('confirmPassword')}
        />
      </FormField>
      {errors.root && <FormAlert>{errors.root.message}</FormAlert>}
      <Button type="submit" size="lg" className="w-full" disabled={reset.isPending}>
        {reset.isPending && <Loader2 className="animate-spin" />}
        Đặt lại mật khẩu
      </Button>
    </form>
  )
}
