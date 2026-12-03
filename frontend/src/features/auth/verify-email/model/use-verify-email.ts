import { useQuery } from '@tanstack/react-query'
import { sessionApi, useSessionStore } from '@/entities/session'
import { emailVerificationApi } from '../api/email-verification'

/**
 * Xác thực email bằng token trong link. Dùng useQuery (không phải useMutation trong useEffect)
 * để StrictMode hay render lại không gửi token hai lần: lần thứ hai sẽ bị báo token đã dùng.
 */
export function useVerifyEmail(token: string | null) {
  return useQuery({
    queryKey: ['auth', 'email-verification', token],
    enabled: token !== null,
    retry: false,
    staleTime: Infinity,
    gcTime: Infinity,
    queryFn: async () => {
      await emailVerificationApi.verify(token!)
      // Đang đăng nhập ở tab này: tải lại User để cập nhật emailVerified.
      const { status, setUser } = useSessionStore.getState()
      if (status === 'authenticated') {
        await sessionApi
          .getMe()
          .then(setUser)
          .catch(() => undefined)
      }
      return true
    },
  })
}
