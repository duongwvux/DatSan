import { Loader2 } from 'lucide-react'
import { useEffect } from 'react'
import { useNavigate } from 'react-router'
import { broadcastSession, useSessionStatus } from '@/entities/session'
import { postLoginRedirect } from '@/features/auth/login'
import { routes } from '@/shared/config'

/**
 * Backend redirect về đây sau khi Google thành công, kèm cookie refresh (không có token trên URL).
 * Trang không tự gọi /auth/refresh: SessionBootstrap đã khôi phục phiên khi tải trang, gọi thêm
 * sẽ gửi cùng một cookie hai lần và bị backend coi là dùng lại token.
 */
export function AuthCallbackPage() {
  const status = useSessionStatus()
  const navigate = useNavigate()

  useEffect(() => {
    if (status === 'authenticated') {
      broadcastSession('login')
      navigate(postLoginRedirect.consume(routes.home), { replace: true })
    } else if (status === 'anonymous') {
      postLoginRedirect.consume()
      navigate(`${routes.login}?error=OAUTH2_LOGIN_FAILED`, { replace: true })
    }
  }, [status, navigate])

  return (
    <div className="flex items-center gap-3 text-muted-foreground" role="status">
      <Loader2 className="size-5 animate-spin" /> Đang đăng nhập…
    </div>
  )
}
