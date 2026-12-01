import { CheckCircle2, Loader2, MailWarning } from 'lucide-react'
import { Link, useSearchParams } from 'react-router'
import { useCurrentUser } from '@/entities/session'
import { ResendVerification, useVerifyEmail } from '@/features/auth/verify-email'
import { routes } from '@/shared/config'
import { Button } from '@/shared/ui'

/** Q01 — mở link xác thực (POST /auth/email-verifications) và gửi lại link. */
export function VerifyEmailPage() {
  const [params] = useSearchParams()
  const token = params.get('token')
  const user = useCurrentUser()
  const state = useVerifyEmail(token)

  return (
    <div className="space-y-6">
      {state.status === 'pending' && (
        <p className="flex items-center gap-3 text-lg">
          <Loader2 className="size-6 animate-spin" /> Đang xác thực email…
        </p>
      )}
      {state.status === 'success' && (
        <>
          <CheckCircle2 className="size-10 text-success" />
          <h1 className="text-3xl font-semibold tracking-[-0.03em]">Email đã được xác thực</h1>
          <p className="text-muted-foreground">Bạn đã có thể đặt sân.</p>
          <Button asChild size="lg">
            <Link to={user ? routes.venues : routes.login}>{user ? 'Tìm sân ngay' : 'Đăng nhập'}</Link>
          </Button>
        </>
      )}
      {(state.status === 'error' || state.status === 'idle') && (
        <>
          <MailWarning className="size-10 text-warning" />
          <h1 className="text-3xl font-semibold tracking-[-0.03em]">
            {state.status === 'error' ? 'Link xác thực không dùng được' : 'Xác thực email'}
          </h1>
          <p className="text-muted-foreground">
            {state.status === 'error'
              ? `${state.message} Link chỉ có hiệu lực 24 giờ và dùng được một lần.`
              : 'Mở link trong email chúng tôi đã gửi để xác thực tài khoản.'}
          </p>
          <ResendVerification defaultEmail={user?.email ?? ''} />
        </>
      )}
    </div>
  )
}
