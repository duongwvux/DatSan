import { MailWarning } from 'lucide-react'
import { useCurrentUser } from '@/entities/session'
import { ResendVerificationButton } from './resend-verification-button'

/** Q01 — nhắc xác thực email khi `emailVerified = false`. */
export function EmailVerificationBanner() {
  const user = useCurrentUser()
  if (!user || user.emailVerified) return null
  return (
    <div role="status" className="border-b border-warning/40 bg-warning/15">
      <div className="container-page flex flex-wrap items-center gap-x-4 gap-y-2 py-2.5 text-sm">
        <MailWarning className="size-4 shrink-0" />
        <p className="flex-1">
          Email <strong>{user.email}</strong> chưa được xác thực. Hãy mở link trong email để có thể đặt sân.
        </p>
        <ResendVerificationButton email={user.email} size="sm" />
      </div>
    </div>
  )
}
