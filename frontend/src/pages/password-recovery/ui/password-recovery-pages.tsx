import { CheckCircle2 } from 'lucide-react'
import { useState } from 'react'
import { Link, useSearchParams } from 'react-router'
import { ForgotPasswordForm, ResetPasswordForm } from '@/features/auth/reset-password'
import { routes } from '@/shared/config'
import { Button } from '@/shared/ui'

export function ForgotPasswordPage() {
  return (
    <div className="space-y-6">
      <div className="space-y-2">
        <h1 className="text-3xl font-semibold tracking-[-0.03em]">Quên mật khẩu</h1>
        <p className="text-muted-foreground">
          Nhập email đã đăng ký, chúng tôi sẽ gửi link đặt lại mật khẩu.
        </p>
      </div>
      <ForgotPasswordForm />
      <Link to={routes.login} className="block text-sm text-muted-foreground hover:underline">
        Quay lại đăng nhập
      </Link>
    </div>
  )
}

export function ResetPasswordPage() {
  const [params] = useSearchParams()
  const token = params.get('token')
  const [done, setDone] = useState(false)

  if (done) {
    return (
      <div className="space-y-6">
        <CheckCircle2 className="size-10 text-success" />
        <h1 className="text-3xl font-semibold tracking-[-0.03em]">Đã đặt lại mật khẩu</h1>
        <Button asChild size="lg">
          <Link to={routes.login}>Đăng nhập bằng mật khẩu mới</Link>
        </Button>
      </div>
    )
  }

  return (
    <div className="space-y-6">
      <h1 className="text-3xl font-semibold tracking-[-0.03em]">Đặt lại mật khẩu</h1>
      {token ? (
        <ResetPasswordForm token={token} onDone={() => setDone(true)} />
      ) : (
        <>
          <p className="text-muted-foreground">
            Link không đầy đủ. Hãy mở lại link trong email hoặc yêu cầu link mới.
          </p>
          <Button asChild variant="outline">
            <Link to={routes.forgotPassword}>Yêu cầu link mới</Link>
          </Button>
        </>
      )}
    </div>
  )
}
