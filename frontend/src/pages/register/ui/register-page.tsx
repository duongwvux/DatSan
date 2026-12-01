import { MailCheck } from 'lucide-react'
import { useState } from 'react'
import { Link } from 'react-router'
import { RegisterForm } from '@/features/auth/register'
import { ResendVerification } from '@/features/auth/verify-email'
import { routes } from '@/shared/config'
import { Button } from '@/shared/ui'

/** UC-02 — đăng ký thành viên. */
export function RegisterPage() {
  const [registeredEmail, setRegisteredEmail] = useState<string | null>(null)

  if (registeredEmail) {
    return (
      <div className="space-y-6">
        <MailCheck className="size-10 text-court-green" />
        <h1 className="text-3xl font-semibold tracking-[-0.03em]">Kiểm tra email của bạn</h1>
        <p className="text-muted-foreground">
          Chúng tôi đã gửi link xác thực tới <strong className="text-foreground">{registeredEmail}</strong>.
          Link có hiệu lực trong 24 giờ và chỉ dùng được một lần. Bạn cần xác thực email trước khi đặt sân.
        </p>
        <ResendVerification defaultEmail={registeredEmail} />
        <Button asChild size="lg">
          <Link to={routes.login}>Đến trang đăng nhập</Link>
        </Button>
      </div>
    )
  }

  return (
    <div className="space-y-8">
      <div className="space-y-2">
        <h1 className="text-4xl font-semibold tracking-[-0.03em]">Tạo tài khoản</h1>
        <p className="text-muted-foreground">Miễn phí. Có tài khoản là xem được giờ trống và đặt sân ngay.</p>
      </div>
      <RegisterForm onRegistered={setRegisteredEmail} />
      <p className="text-center text-sm text-muted-foreground">
        Đã có tài khoản?{' '}
        <Link to={routes.login} className="font-medium text-primary hover:underline">
          Đăng nhập
        </Link>
      </p>
    </div>
  )
}
