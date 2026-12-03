import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { Loader2 } from 'lucide-react'
import { useForm } from 'react-hook-form'
import { z } from 'zod'
import { broadcastSession, useSessionStore } from '@/entities/session'
import { http } from '@/shared/api'
import { applyServerFieldErrors, newPasswordSchema } from '@/shared/lib'
import { Button, Input, Label } from '@/shared/ui'

const schema = z
  .object({
    currentPassword: z.string().min(1, 'Vui lòng nhập mật khẩu hiện tại'),
    newPassword: newPasswordSchema,
    confirmPassword: z.string().min(1, 'Vui lòng nhập lại mật khẩu mới'),
  })
  .refine((values) => values.newPassword === values.confirmPassword, {
    path: ['confirmPassword'],
    message: 'Mật khẩu nhập lại không khớp',
  })
  .refine((values) => values.newPassword !== values.currentPassword, {
    path: ['newPassword'],
    message: 'Mật khẩu mới cần khác mật khẩu hiện tại',
  })

type Values = z.infer<typeof schema>

/**
 * POST /users/me/password-changes → 204. Backend thu hồi mọi phiên (kể cả phiên này) và xóa
 * cookie refresh; client dọn phiên rồi để trang đưa người dùng về đăng nhập.
 * Sai mật khẩu hiện tại: 400 VALIDATION_FAILED, field `currentPassword`.
 */
export function ChangePasswordForm({ onSuccess }: { onSuccess: () => void }) {
  const queryClient = useQueryClient()
  const form = useForm<Values>({
    resolver: zodResolver(schema),
    defaultValues: { currentPassword: '', newPassword: '', confirmPassword: '' },
  })

  const mutation = useMutation({
    mutationFn: ({ currentPassword, newPassword }: Values) =>
      http.post<void>('/users/me/password-changes', { currentPassword, newPassword }),
    onSuccess: () => {
      useSessionStore.getState().signOut()
      queryClient.clear()
      broadcastSession('logout')
      onSuccess()
    },
    onError: (error) => {
      if (applyServerFieldErrors(error, form.setError, ['currentPassword', 'newPassword'] as const)) return
      form.setError('root', { message: error.message })
    },
  })

  const { errors } = form.formState

  const field = (name: keyof Values, label: string, autoComplete: string) => (
    <div className="space-y-2">
      <Label htmlFor={name}>{label}</Label>
      <Input
        id={name}
        type="password"
        autoComplete={autoComplete}
        aria-invalid={!!errors[name]}
        {...form.register(name)}
      />
      {errors[name] && <p className="text-sm text-destructive">{errors[name].message}</p>}
    </div>
  )

  return (
    <form onSubmit={form.handleSubmit((values) => mutation.mutate(values))} className="space-y-4" noValidate>
      {field('currentPassword', 'Mật khẩu hiện tại', 'current-password')}
      {field('newPassword', 'Mật khẩu mới', 'new-password')}
      {field('confirmPassword', 'Nhập lại mật khẩu mới', 'new-password')}
      {errors.root && (
        <p role="alert" className="rounded-md bg-destructive/10 px-3 py-2 text-sm text-destructive">
          {errors.root.message}
        </p>
      )}
      <Button type="submit" disabled={mutation.isPending}>
        {mutation.isPending && <Loader2 className="animate-spin" />}
        Đổi mật khẩu
      </Button>
    </form>
  )
}
