import { CircleCheck, CircleX, Loader2 } from 'lucide-react'
import { useEffect, useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router'
import { useCurrentUser } from '@/entities/session'
import { ResendVerificationButton, useVerifyEmail } from '@/features/auth/verify-email'
import { ApiError } from '@/shared/api'
import { routes } from '@/shared/config'
import { readHashParam } from '@/shared/lib'
import { Button } from '@/shared/ui'

/** Link trong email: `/verify-email#token=...`. */
export function VerifyEmailPage() {
  const location = useLocation()
  const navigate = useNavigate()
  const user = useCurrentUser()
  const hashToken = readHashParam(location.hash, 'token')
  const [token, setToken] = useState(hashToken)
  // Mở link khác trong cùng tab chỉ đổi fragment, trang không tải lại: nhận token mới.
  if (hashToken && hashToken !== token) setToken(hashToken)
  const verification = useVerifyEmail(token)

  // Xóa token khỏi thanh địa chỉ và lịch sử trình duyệt sau khi đã đọc.
  useEffect(() => {
    if (location.hash) navigate(location.pathname, { replace: true })
  }, [location.hash, location.pathname, navigate])

  if (token && verification.isPending) {
    return (
      <div className="flex items-center gap-3 text-muted-foreground">
        <Loader2 className="size-5 animate-spin" /> Đang xác thực email…
      </div>
    )
  }

  if (verification.isSuccess) {
    return (
      <div>
        <CircleCheck className="size-12 text-success" />
        <h1 className="mt-6 text-4xl font-semibold tracking-[-0.03em]">Email đã được xác thực</h1>
        <p className="mt-4 text-muted-foreground">Tài khoản của bạn đã sẵn sàng để đặt sân.</p>
        <Button asChild size="lg" className="mt-8 w-full">
          <Link to={user ? routes.venues : routes.login}>{user ? 'Tìm sân ngay' : 'Đăng nhập'}</Link>
        </Button>
      </div>
    )
  }

  const error = verification.error
  const isTemporary = error instanceof ApiError && (error.status === 0 || error.status >= 500)

  return (
    <div>
      <CircleX className="size-12 text-destructive" />
      <h1 className="mt-6 text-4xl font-semibold tracking-[-0.03em]">
        {isTemporary ? 'Chưa xác thực được' : 'Link không còn dùng được'}
      </h1>
      <p className="mt-4 text-muted-foreground">
        {isTemporary
          ? error.message
          : 'Link xác thực đã hết hạn, đã được dùng hoặc không đúng. Bạn có thể nhận link mới.'}
      </p>
      <div className="mt-8 grid gap-3">
        {isTemporary ? (
          <Button size="lg" onClick={() => verification.refetch()}>
            Thử lại
          </Button>
        ) : user ? (
          user.emailVerified ? (
            <Button asChild size="lg">
              <Link to={routes.home}>Về trang chủ</Link>
            </Button>
          ) : (
            <ResendVerificationButton email={user.email} variant="default" />
          )
        ) : (
          <>
            <p className="text-sm text-muted-foreground">
              Đăng nhập rồi vào Hồ sơ để gửi lại email xác thực.
            </p>
            <Button asChild size="lg">
              <Link to={routes.login} state={{ from: routes.profile }}>
                Đăng nhập
              </Link>
            </Button>
          </>
        )}
      </div>
    </div>
  )
}
