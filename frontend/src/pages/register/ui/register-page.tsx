import { MailCheck } from 'lucide-react'
import { useState } from 'react'
import { Link, Navigate } from 'react-router'
import { useSessionStatus } from '@/entities/session'
import { GoogleLoginButton } from '@/features/auth/login'
import { RegisterForm } from '@/features/auth/register'
import { ResendVerificationButton } from '@/features/auth/verify-email'
import { env, routes } from '@/shared/config'

function CheckEmail({ email }: { email: string }) {
  return (
    <div>
      <div className="grid size-12 place-items-center rounded-full bg-court-mint text-court-green-deep">
        <MailCheck className="size-6" />
      </div>
      <h1 className="mt-6 text-4xl font-semibold tracking-[-0.03em]">Kiểm tra email</h1>
      <p className="mt-4 text-muted-foreground">
        Chúng tôi đã gửi link xác thực tới <strong className="text-foreground">{email}</strong>. Mở link trong
        24 giờ để kích hoạt tài khoản, rồi đăng nhập.
      </p>
      <div className="mt-8 grid gap-3">
        <ResendVerificationButton email={email} />
        <Link to={routes.login} className="text-center text-sm font-medium text-primary hover:underline">
          Đến trang đăng nhập
        </Link>
      </div>
    </div>
  )
}

export function RegisterPage() {
  const status = useSessionStatus()
  const [sentTo, setSentTo] = useState<string | null>(null)

  if (status === 'authenticated') return <Navigate to={routes.home} replace />
  if (sentTo) return <CheckEmail email={sentTo} />

  return (
    <>
      <h1 className="text-4xl font-semibold tracking-[-0.03em]">Tạo tài khoản</h1>
      <div className="mt-8 space-y-4">
        <RegisterForm onSuccess={setSentTo} />
        {env.googleLoginEnabled && (
          <>
            <div className="flex items-center gap-3 text-xs text-muted-foreground">
              <span className="h-px flex-1 bg-border" />
              hoặc
              <span className="h-px flex-1 bg-border" />
            </div>
            <GoogleLoginButton redirectTo={routes.home} />
          </>
        )}
      </div>
      <p className="mt-6 text-center text-sm text-muted-foreground">
        Đã có tài khoản?{' '}
        <Link to={routes.login} className="font-medium text-primary hover:underline">
          Đăng nhập
        </Link>
      </p>
    </>
  )
}
