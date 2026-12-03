import { useMutation, useQueryClient } from '@tanstack/react-query'
import { toast } from 'sonner'
import { broadcastSession, sessionApi, useSessionStore } from '@/entities/session'

/**
 * Đăng xuất: backend thu hồi phiên và xóa cookie refresh (POST /auth/logout, cần CSRF).
 * Phía client luôn được dọn ngay, kể cả khi request lỗi. Nếu lỗi thì cookie HttpOnly có thể
 * vẫn còn, nên báo người dùng và cho thử lại thay vì nói là đã đăng xuất xong.
 */
export function useLogout() {
  const queryClient = useQueryClient()

  const logout = useMutation({
    mutationFn: () => sessionApi.logout(),
    onMutate: () => {
      // Dọn trước khi gọi mạng để refresh/getMe đang bay không đăng nhập lại.
      useSessionStore.getState().signOut()
      queryClient.clear()
      broadcastSession('logout')
    },
    onError: () => {
      toast.error('Chưa đăng xuất hẳn được do lỗi kết nối.', {
        action: { label: 'Thử lại', onClick: () => logout.mutate() },
      })
    },
  })

  return logout
}
