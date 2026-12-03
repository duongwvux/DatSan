import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation } from '@tanstack/react-query'
import { Loader2 } from 'lucide-react'
import { useForm } from 'react-hook-form'
import { Link } from 'react-router'
import { broadcastSession, sessionApi, useSessionStore } from '@/entities/session'
import { accessTokenStore } from '@/shared/api'
import { routes } from '@/shared/config'
import { Button, Input, Label } from '@/shared/ui'
import { loginErrorMessage } from '../lib/error-messages'
import { loginSchema, type LoginValues } from '../model/login-schema'

/** F02 — đăng nhập bằng email/mật khẩu. Sai 5 lần backend khóa tạm 15 phút (429 + Retry-After). */
export function LoginForm({ onSuccess }: { onSuccess?: () => void }) {
  const signIn = useSessionStore((state) => state.signIn)
  const form = useForm<LoginValues>({
    resolver: zodResolver(loginSchema),
    defaultValues: { email: '', password: '' },
  })

  const login = useMutation({
    mutationFn: async (values: LoginValues) => {
      const { accessToken } = await sessionApi.login(values)
      // GET /users/me cần Bearer: ghi token trước, rồi mới đánh dấu đã đăng nhập khi có User.
      accessTokenStore.set(accessToken)
      try {
        signIn(accessToken, await sessionApi.getMe())
      } catch (error) {
        accessTokenStore.set(null)
        throw error
      }
    },
    onSuccess: () => {
      broadcastSession('login')
      onSuccess?.()
    },
    onError: (error) => form.setError('root', { message: loginErrorMessage(error) }),
  })

  const { errors } = form.formState

  return (
    <form onSubmit={form.handleSubmit((values) => login.mutate(values))} className="space-y-4" noValidate>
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
      <div className="space-y-2">
        <div className="flex items-baseline justify-between">
          <Label htmlFor="password">Mật khẩu</Label>
          <Link
            to={routes.forgotPassword}
            className="text-sm text-muted-foreground underline-offset-4 hover:text-foreground hover:underline"
          >
            Quên mật khẩu?
          </Link>
        </div>
        <Input
          id="password"
          type="password"
          autoComplete="current-password"
          aria-invalid={!!errors.password}
          {...form.register('password')}
        />
        {errors.password && <p className="text-sm text-destructive">{errors.password.message}</p>}
      </div>
      {errors.root && (
        <p role="alert" className="rounded-md bg-destructive/10 px-3 py-2 text-sm text-destructive">
          {errors.root.message}
        </p>
      )}
      <Button type="submit" className="w-full" size="lg" disabled={login.isPending}>
        {login.isPending && <Loader2 className="animate-spin" />}
        Đăng nhập
      </Button>
    </form>
  )
}
