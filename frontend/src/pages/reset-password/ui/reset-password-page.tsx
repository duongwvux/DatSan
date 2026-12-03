import { CircleCheck, CircleX } from 'lucide-react'
import { useEffect, useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router'
import { ResetPasswordForm } from '@/features/auth/reset-password'
import { routes } from '@/shared/config'
import { readHashParam } from '@/shared/lib'
import { Button } from '@/shared/ui'

type Outcome = 'form' | 'done' | 'invalid'

/** Link trong email: `/reset-password#token=...`. Mở trang không tiêu thụ token; chỉ khi gửi form. */
export function ResetPasswordPage() {
  const location = useLocation()
  const navigate = useNavigate()
  const hashToken = readHashParam(location.hash, 'token')
  const [token, setToken] = useState(hashToken)
  const [outcome, setOutcome] = useState<Outcome>(hashToken ? 'form' : 'invalid')
  // Mở link khác trong cùng tab chỉ đổi fragment, trang không tải lại: nhận token mới.
  if (hashToken && hashToken !== token) {
    setToken(hashToken)
    setOutcome('form')
  }

  // Xóa token khỏi thanh địa chỉ và lịch sử trình duyệt sau khi đã đọc.
  useEffect(() => {
    if (location.hash) navigate(location.pathname, { replace: true })
  }, [location.hash, location.pathname, navigate])

  if (outcome === 'done') {
    return (
      <div>
        <CircleCheck className="size-12 text-success" />
        <h1 className="mt-6 text-4xl font-semibold tracking-[-0.03em]">Đã đặt mật khẩu mới</h1>
        <p className="mt-4 text-muted-foreground">
          Bạn đăng nhập lại bằng mật khẩu mới nhé. Các thiết bị khác cũng đã được đăng xuất.
        </p>
        <Button asChild size="lg" className="mt-8 w-full">
          <Link to={routes.login}>Đăng nhập</Link>
        </Button>
      </div>
    )
  }

  if (outcome === 'invalid' || !token) {
    return (
      <div>
        <CircleX className="size-12 text-destructive" />
        <h1 className="mt-6 text-4xl font-semibold tracking-[-0.03em]">Link không còn dùng được</h1>
        <p className="mt-4 text-muted-foreground">
          Link đặt lại mật khẩu chỉ dùng được một lần trong 15 phút. Bạn hãy yêu cầu link mới.
        </p>
        <Button asChild size="lg" className="mt-8 w-full">
          <Link to={routes.forgotPassword}>Gửi link mới</Link>
        </Button>
      </div>
    )
  }

  return (
    <>
      <h1 className="text-4xl font-semibold tracking-[-0.03em]">Đặt mật khẩu mới</h1>
      <div className="mt-8">
        <ResetPasswordForm
          token={token}
          onSuccess={() => setOutcome('done')}
          onInvalidToken={() => setOutcome('invalid')}
        />
      </div>
    </>
  )
}
