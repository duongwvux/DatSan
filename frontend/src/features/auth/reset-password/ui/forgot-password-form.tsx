import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation } from '@tanstack/react-query'
import { Loader2 } from 'lucide-react'
import { useForm } from 'react-hook-form'
import { z } from 'zod'
import { Button, Input, Label } from '@/shared/ui'
import { passwordResetApi } from '../api/password-reset'

const schema = z.object({
  email: z.string().trim().min(1, 'Vui lòng nhập email').pipe(z.email('Email không hợp lệ')),
})

type Values = z.infer<typeof schema>

/** F03 — yêu cầu link đặt lại mật khẩu. */
export function ForgotPasswordForm({
  defaultEmail = '',
  onSent,
}: {
  defaultEmail?: string
  onSent: (email: string) => void
}) {
  const form = useForm<Values>({ resolver: zodResolver(schema), defaultValues: { email: defaultEmail } })

  const mutation = useMutation({
    mutationFn: ({ email }: Values) => passwordResetApi.request(email),
    onSuccess: (_, { email }) => onSent(email),
    onError: (error) => form.setError('root', { message: error.message }),
  })

  const { errors } = form.formState

  return (
    <form onSubmit={form.handleSubmit((values) => mutation.mutate(values))} className="space-y-4" noValidate>
      <div className="space-y-2">
        <Label htmlFor="email">Email</Label>
        <Input
          id="email"
          type="email"
          autoComplete="email"
          aria-invalid={!!errors.email}
          {...form.register('email')}
        />
        {errors.email && <p className="text-sm text-destructive">{errors.email.message}</p>}
      </div>
      {errors.root && (
        <p role="alert" className="rounded-md bg-destructive/10 px-3 py-2 text-sm text-destructive">
          {errors.root.message}
        </p>
      )}
      <Button type="submit" className="w-full" size="lg" disabled={mutation.isPending}>
        {mutation.isPending && <Loader2 className="animate-spin" />}
        Gửi link đặt lại mật khẩu
      </Button>
    </form>
  )
}
