import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation } from '@tanstack/react-query'
import { Loader2 } from 'lucide-react'
import { useForm } from 'react-hook-form'
import { Link } from 'react-router'
import { sessionApi, useSessionStore } from '@/entities/session'
import { OAUTH_RETURN_KEY, routes } from '@/shared/config'
import { Button, FormAlert, Input, Label } from '@/shared/ui'
import { loginErrorMessage } from '../model/login-error'
import { loginSchema, type LoginValues } from '../model/login-schema'

/** UC-03 — đăng nhập bằng email/mật khẩu hoặc Google (Q18). */
export function LoginForm({
  onSuccess,
  googleError,
  returnTo,
}: {
  onSuccess?: () => void
  googleError?: boolean
  /** Trang quay lại sau khi đăng nhập Google. */
  returnTo?: string
}) {
  const signIn = useSessionStore((state) => state.signIn)
  const form = useForm<LoginValues>({
    resolver: zodResolver(loginSchema),
    defaultValues: { email: '', password: '' },
  })

  const login = useMutation({
    mutationFn: async (values: LoginValues) => {
      const { accessToken } = await sessionApi.login(values)
      signIn(accessToken, await sessionApi.getMe())
    },
    onSuccess,
    onError: (error) => form.setError('root', { message: loginErrorMessage(error) }),
  })

  const { errors } = form.formState

  return (
    <form onSubmit={form.handleSubmit((values) => login.mutate(values))} className="space-y-4" noValidate>
      {googleError && !errors.root && (
        <FormAlert>Đăng nhập Google không thành công. Vui lòng thử lại hoặc dùng email.</FormAlert>
      )}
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
        <div className="flex items-center justify-between">
          <Label htmlFor="password">Mật khẩu</Label>
          <Link
            to={routes.forgotPassword}
            className="text-sm text-muted-foreground underline-offset-4 hover:underline"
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
      {errors.root && <FormAlert>{errors.root.message}</FormAlert>}
      <Button type="submit" className="w-full" size="lg" disabled={login.isPending}>
        {login.isPending && <Loader2 className="animate-spin" />}
        Đăng nhập
      </Button>
      <Button variant="outline" className="w-full" size="lg" asChild>
        <a
          href="/oauth2/authorization/google"
          onClick={() => returnTo && sessionStorage.setItem(OAUTH_RETURN_KEY, returnTo)}
        >
          Tiếp tục với Google
        </a>
      </Button>
    </form>
  )
}
