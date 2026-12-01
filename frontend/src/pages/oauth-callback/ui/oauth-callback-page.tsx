import { Loader2 } from 'lucide-react'
import { useEffect, useRef } from 'react'
import { useNavigate, useSearchParams } from 'react-router'
import { sessionApi, useSessionStore } from '@/entities/session'
import { OAUTH_RETURN_KEY, routes } from '@/shared/config'

/**
 * Q18: backend đặt cookie refresh rồi chuyển về `/oauth2/callback`; frontend gọi POST /auth/refresh,
 * nạp phiên và chuyển về trang trước đó. Lỗi (`?error=`) hoặc refresh thất bại → về trang đăng nhập kèm thông báo.
 */
export function OAuthCallbackPage() {
  const navigate = useNavigate()
  const [params] = useSearchParams()
  const started = useRef(false)

  useEffect(() => {
    if (started.current) return
    started.current = true
    const returnTo = sessionStorage.getItem(OAUTH_RETURN_KEY) || routes.home
    sessionStorage.removeItem(OAUTH_RETURN_KEY)

    const fail = () => {
      void navigate(`${routes.login}?oauthError=1`, { replace: true })
    }
    if (params.get('error')) {
      fail()
      return
    }

    sessionApi
      .restore()
      .then((user) => {
        if (!user) return fail()
        useSessionStore.getState().setUser(user)
        navigate(returnTo.startsWith('/') ? returnTo : routes.home, { replace: true })
      })
      .catch(fail)
  }, [navigate, params])

  return (
    <p className="flex items-center gap-3 text-lg">
      <Loader2 className="size-6 animate-spin" /> Đang hoàn tất đăng nhập Google…
    </p>
  )
}
