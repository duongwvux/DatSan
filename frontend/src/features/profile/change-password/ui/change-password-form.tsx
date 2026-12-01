import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation } from '@tanstack/react-query'
import { Loader2 } from 'lucide-react'
import { useForm } from 'react-hook-form'
import { toast } from 'sonner'
import { z } from 'zod'
import { passwordSchema, sessionApi } from '@/entities/session'
import { ApiError, errorMessage } from '@/shared/api'
import { Button, FormAlert, FormField, Input } from '@/shared/ui'

const schema = z
  .object({
    currentPassword: z.string().min(1, 'Vui lòng nhập mật khẩu hiện tại'),
    newPassword: passwordSchema,
    confirmPassword: z.string().min(1, 'Vui lòng nhập lại mật khẩu mới'),
  })
  .refine((values) => values.newPassword === values.confirmPassword, {
    path: ['confirmPassword'],
    message: 'Mật khẩu nhập lại không khớp',
  })
  .refine((values) => values.newPassword !== values.currentPassword, {
    path: ['newPassword'],
    message: 'Mật khẩu mới phải khác mật khẩu hiện tại',
  })
type Values = z.input<typeof schema>

/** POST /users/me/password-changes. */
export function ChangePasswordForm() {
  const form = useForm<Values>({
    resolver: zodResolver(schema),
    defaultValues: { currentPassword: '', newPassword: '', confirmPassword: '' },
  })
  const change = useMutation({
    mutationFn: (values: Values) =>
      sessionApi.changePassword({ currentPassword: values.currentPassword, newPassword: values.newPassword }),
    onSuccess: () => {
      form.reset()
      toast.success('Đã đổi mật khẩu.')
    },
    onError: (error) => {
      const field =
        error instanceof ApiError ? error.fieldErrors.find((item) => item.field === 'currentPassword') : null
      if (field) return form.setError('currentPassword', { message: field.message })
      form.setError('root', { message: errorMessage(error) })
    },
  })
  const { errors } = form.formState

  return (
    <form onSubmit={form.handleSubmit((values) => change.mutate(values))} className="space-y-4" noValidate>
      <FormField label="Mật khẩu hiện tại" htmlFor="current-password" error={errors.currentPassword?.message}>
        <Input
          id="current-password"
          type="password"
          autoComplete="current-password"
          {...form.register('currentPassword')}
        />
      </FormField>
      <div className="grid gap-4 sm:grid-cols-2">
        <FormField label="Mật khẩu mới" htmlFor="new-password" error={errors.newPassword?.message}>
          <Input
            id="new-password"
            type="password"
            autoComplete="new-password"
            {...form.register('newPassword')}
          />
        </FormField>
        <FormField
          label="Nhập lại mật khẩu mới"
          htmlFor="confirm-password"
          error={errors.confirmPassword?.message}
        >
          <Input
            id="confirm-password"
            type="password"
            autoComplete="new-password"
            {...form.register('confirmPassword')}
          />
        </FormField>
      </div>
      {errors.root && <FormAlert>{errors.root.message}</FormAlert>}
      <Button type="submit" variant="outline" disabled={change.isPending}>
        {change.isPending && <Loader2 className="animate-spin" />}
        Đổi mật khẩu
      </Button>
    </form>
  )
}
