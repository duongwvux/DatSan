import { Link, Navigate, useLocation, useNavigate, useSearchParams } from 'react-router'
import { useSessionStatus } from '@/entities/session'
import { GoogleLoginButton, LoginForm, googleLoginErrorMessage } from '@/features/auth/login'
import { env, routes } from '@/shared/config'
import { safeRedirectPath } from '@/shared/lib'

export function LoginPage() {
  const navigate = useNavigate()
  const location = useLocation()
  const [searchParams] = useSearchParams()
  const status = useSessionStatus()
  const from = safeRedirectPath((location.state as { from?: unknown } | null)?.from, routes.home)
  const googleError = googleLoginErrorMessage(searchParams.get('error'))

  if (status === 'authenticated') return <Navigate to={from} replace />

  return (
    <>
      <h1 className="text-4xl font-semibold tracking-[-0.03em]">Đăng nhập</h1>
      {googleError && (
        <p role="alert" className="mt-6 rounded-md bg-destructive/10 px-3 py-2 text-sm text-destructive">
          {googleError}
        </p>
      )}
      <div className="mt-8 space-y-4">
        <LoginForm onSuccess={() => navigate(from, { replace: true })} />
        {env.googleLoginEnabled && (
          <>
            <div className="flex items-center gap-3 text-xs text-muted-foreground">
              <span className="h-px flex-1 bg-border" />
              hoặc
              <span className="h-px flex-1 bg-border" />
            </div>
            <GoogleLoginButton redirectTo={from} />
          </>
        )}
      </div>
      <p className="mt-6 text-center text-sm text-muted-foreground">
        Chưa có tài khoản?{' '}
        <Link to={routes.register} className="font-medium text-primary hover:underline">
          Đăng ký miễn phí
        </Link>
      </p>
    </>
  )
}
