import { useQueryClient } from '@tanstack/react-query'
import { useEffect, type ReactNode } from 'react'
import { toast } from 'sonner'
import {
  applyRestoredSession,
  sessionApi,
  sessionGeneration,
  subscribeSession,
  useSessionStore,
} from '@/entities/session'
import { onSessionExpired } from '@/shared/api'

/** Khôi phục phiên bằng cookie refresh. Lỗi tạm thời thì coi như chưa đăng nhập và cho thử lại. */
function restoreSession() {
  const startedAt = sessionGeneration()
  sessionApi
    .restore()
    .then((user) => applyRestoredSession(user, startedAt))
    .catch(() => {
      applyRestoredSession(null, startedAt)
      toast.error('Không kết nối được máy chủ.', {
        id: 'session-restore',
        action: { label: 'Thử lại', onClick: restoreSession },
      })
    })
}

/**
 * Vòng đời phiên ở cấp ứng dụng:
 * - Khi tải trang: thử khôi phục phiên. Không chặn render; route cần đăng nhập chờ `status !== 'unknown'`.
 *   Trang `/auth/callback` (sau Google) cũng chỉ chờ kết quả này, không tự gọi refresh lần nữa.
 * - Tab khác đăng nhập/đăng xuất: đồng bộ theo.
 * - Phiên hết hiệu lực giữa chừng (refresh bị từ chối, tài khoản bị khóa): xóa phiên phía client.
 */
export function SessionBootstrap({ children }: { children: ReactNode }) {
  const queryClient = useQueryClient()

  useEffect(() => {
    restoreSession()

    const clearLocalSession = () => {
      useSessionStore.getState().signOut()
      queryClient.clear()
    }

    onSessionExpired(() => {
      if (useSessionStore.getState().status !== 'authenticated') return
      clearLocalSession()
      toast.info('Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.', { id: 'session-expired' })
    })

    const unsubscribe = subscribeSession((event) => {
      if (event === 'logout') clearLocalSession()
      else restoreSession()
    })

    return () => {
      onSessionExpired(null)
      unsubscribe()
    }
  }, [queryClient])

  return children
}
