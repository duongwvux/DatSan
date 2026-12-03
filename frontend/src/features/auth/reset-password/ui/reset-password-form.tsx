import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { Loader2 } from 'lucide-react'
import { useForm } from 'react-hook-form'
import { z } from 'zod'
import { broadcastSession, useSessionStore } from '@/entities/session'
import { ApiError } from '@/shared/api'
import { applyServerFieldErrors, newPasswordSchema } from '@/shared/lib'
import { Button, Input, Label } from '@/shared/ui'
import { passwordResetApi } from '../api/password-reset'

const schema = z
  .object({
    newPassword: newPasswordSchema,
    confirmPassword: z.string().min(1, 'Vui lòng nhập lại mật khẩu'),
  })
  .refine((values) => values.newPassword === values.confirmPassword, {
    path: ['confirmPassword'],
    message: 'Mật khẩu nhập lại không khớp',
  })

type Values = z.infer<typeof schema>

/** F03 — đặt mật khẩu mới bằng token trong link email. */
export function ResetPasswordForm({
  token,
  onSuccess,
  onInvalidToken,
}: {
  token: string
  onSuccess: () => void
  onInvalidToken: () => void
}) {
  const queryClient = useQueryClient()
  const form = useForm<Values>({
    resolver: zodResolver(schema),
    defaultValues: { newPassword: '', confirmPassword: '' },
  })

  const mutation = useMutation({
    mutationFn: ({ newPassword }: Values) => passwordResetApi.reset(token, newPassword),
    onSuccess: () => {
      // Backend đã thu hồi mọi phiên của tài khoản, kể cả phiên đang mở ở trình duyệt này.
      if (useSessionStore.getState().status === 'authenticated') {
        useSessionStore.getState().signOut()
        queryClient.clear()
        broadcastSession('logout')
      }
      onSuccess()
    },
    onError: (error) => {
      if (error instanceof ApiError && error.is('PASSWORD_RESET_TOKEN_INVALID')) {
        onInvalidToken()
        return
      }
      if (applyServerFieldErrors(error, form.setError, ['newPassword'] as const)) return
      form.setError('root', { message: error.message })
    },
  })

  const { errors } = form.formState

  return (
    <form onSubmit={form.handleSubmit((values) => mutation.mutate(values))} className="space-y-4" noValidate>
      <div className="space-y-2">
        <Label htmlFor="newPassword">Mật khẩu mới</Label>
        <Input
          id="newPassword"
          type="password"
          autoComplete="new-password"
          aria-invalid={!!errors.newPassword}
          {...form.register('newPassword')}
        />
        {errors.newPassword && <p className="text-sm text-destructive">{errors.newPassword.message}</p>}
      </div>
      <div className="space-y-2">
        <Label htmlFor="confirmPassword">Nhập lại mật khẩu mới</Label>
        <Input
          id="confirmPassword"
          type="password"
          autoComplete="new-password"
          aria-invalid={!!errors.confirmPassword}
          {...form.register('confirmPassword')}
        />
        {errors.confirmPassword && (
          <p className="text-sm text-destructive">{errors.confirmPassword.message}</p>
        )}
      </div>
      {errors.root && (
        <p role="alert" className="rounded-md bg-destructive/10 px-3 py-2 text-sm text-destructive">
          {errors.root.message}
        </p>
      )}
      <Button type="submit" className="w-full" size="lg" disabled={mutation.isPending}>
        {mutation.isPending && <Loader2 className="animate-spin" />}
        Đặt mật khẩu mới
      </Button>
    </form>
  )
}
