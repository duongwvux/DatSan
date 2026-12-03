import { ArrowLeft, MailCheck } from 'lucide-react'
import { useState } from 'react'
import { Link } from 'react-router'
import { ForgotPasswordForm } from '@/features/auth/reset-password'
import { routes } from '@/shared/config'
import { Button } from '@/shared/ui'

export function ForgotPasswordPage() {
  const [sentTo, setSentTo] = useState<string | null>(null)

  if (sentTo) {
    return (
      <div>
        <div className="grid size-12 place-items-center rounded-full bg-court-mint text-court-green-deep">
          <MailCheck className="size-6" />
        </div>
        <h1 className="mt-6 text-4xl font-semibold tracking-[-0.03em]">Kiểm tra email</h1>
        {/* Không khẳng định email có tài khoản: backend luôn trả 202 như nhau. */}
        <p className="mt-4 text-muted-foreground">
          Nếu <strong className="text-foreground">{sentTo}</strong> đã đăng ký DatSan, bạn sẽ nhận được link
          đặt lại mật khẩu trong vài phút. Link dùng được trong 15 phút.
        </p>
        <div className="mt-8 grid gap-3">
          <Button variant="outline" size="lg" onClick={() => setSentTo(null)}>
            Gửi lại
          </Button>
          <Link to={routes.login} className="text-center text-sm font-medium text-primary hover:underline">
            Quay lại đăng nhập
          </Link>
        </div>
      </div>
    )
  }

  return (
    <>
      <Link
        to={routes.login}
        className="mb-6 inline-flex w-fit items-center gap-1 text-sm text-muted-foreground hover:text-foreground"
      >
        <ArrowLeft className="size-4" /> Đăng nhập
      </Link>
      <h1 className="text-4xl font-semibold tracking-[-0.03em]">Quên mật khẩu</h1>
      <p className="mt-4 text-muted-foreground">
        Nhập email bạn dùng để đăng ký, chúng tôi gửi link đặt lại.
      </p>
      <div className="mt-8">
        <ForgotPasswordForm onSent={setSentTo} />
      </div>
    </>
  )
}
