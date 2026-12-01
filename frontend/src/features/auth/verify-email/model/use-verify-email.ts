import { useEffect, useRef, useState } from 'react'
import { sessionApi, useSessionStore } from '@/entities/session'
import { errorMessage } from '@/shared/api'

type State = { status: 'idle' | 'pending' | 'success' } | { status: 'error'; message: string }

/** Gọi POST /auth/email-verifications một lần khi mở link; cập nhật phiên nếu đang đăng nhập. */
export function useVerifyEmail(token: string | null) {
  const [state, setState] = useState<State>({ status: token ? 'pending' : 'idle' })
  const started = useRef(false)

  useEffect(() => {
    if (!token || started.current) return
    started.current = true
    sessionApi
      .verifyEmail(token)
      .then(async () => {
        setState({ status: 'success' })
        const { user, setUser } = useSessionStore.getState()
        if (user) setUser({ ...user, emailVerified: true })
      })
      .catch((error: unknown) =>
        setState({
          status: 'error',
          message: errorMessage(error, 'Link xác thực không hợp lệ hoặc đã hết hạn.'),
        }),
      )
  }, [token])

  return state
}
