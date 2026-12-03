import { create } from 'zustand'
import { accessTokenStore } from '@/shared/api'
import type { CurrentUser, Role } from './types'

type SessionStatus = 'unknown' | 'authenticated' | 'anonymous'

interface SessionState {
  status: SessionStatus
  user: CurrentUser | null
  signIn: (accessToken: string, user: CurrentUser) => void
  setUser: (user: CurrentUser) => void
  /** Xóa access token và User khỏi bộ nhớ. Cookie refresh do backend xóa khi gọi logout. */
  signOut: () => void
  markAnonymous: () => void
}

export const useSessionStore = create<SessionState>((set) => ({
  status: 'unknown',
  user: null,
  signIn: (accessToken, user) => {
    accessTokenStore.set(accessToken)
    set({ status: 'authenticated', user })
  },
  setUser: (user) => set({ status: 'authenticated', user }),
  signOut: () => {
    accessTokenStore.revoke()
    set({ status: 'anonymous', user: null })
  },
  markAnonymous: () => set({ status: 'anonymous', user: null }),
}))

export const useCurrentUser = () => useSessionStore((state) => state.user)

export const useSessionStatus = () => useSessionStore((state) => state.status)

export const useHasRole = (role: Role) =>
  useSessionStore((state) => state.user?.roles.includes(role) ?? false)

/**
 * Áp kết quả khôi phục phiên, trừ khi người dùng đã đăng xuất trong lúc chờ
 * (generation của access token đã đổi).
 */
export const sessionGeneration = () => accessTokenStore.generation()

export function applyRestoredSession(user: CurrentUser | null, startedAt: number) {
  if (accessTokenStore.generation() !== startedAt) return
  const { setUser, markAnonymous } = useSessionStore.getState()
  if (user) setUser(user)
  else markAnonymous()
}
