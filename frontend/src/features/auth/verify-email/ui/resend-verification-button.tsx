import { useMutation } from '@tanstack/react-query'
import { Loader2 } from 'lucide-react'
import { useEffect, useState } from 'react'
import { toast } from 'sonner'
import { Button } from '@/shared/ui'
import { emailVerificationApi } from '../api/email-verification'

const COOLDOWN_SECONDS = 60

/** Gửi lại email xác thực, chờ 60 giây giữa hai lần (khớp `resend-cooldown` của backend). */
export function ResendVerificationButton({
  email,
  variant = 'outline',
  size,
  className,
}: {
  email: string
  variant?: 'outline' | 'default' | 'link'
  size?: 'default' | 'sm' | 'lg'
  className?: string
}) {
  const [secondsLeft, setSecondsLeft] = useState(0)

  useEffect(() => {
    if (secondsLeft <= 0) return
    const timer = setTimeout(() => setSecondsLeft((value) => value - 1), 1000)
    return () => clearTimeout(timer)
  }, [secondsLeft])

  const resend = useMutation({
    mutationFn: () => emailVerificationApi.resend(email),
    onSuccess: () => {
      setSecondsLeft(COOLDOWN_SECONDS)
      toast.success('Đã gửi lại email. Bạn kiểm tra cả thư mục spam nhé.')
    },
    onError: (error) => toast.error(error.message),
  })

  return (
    <Button
      type="button"
      variant={variant}
      size={size}
      className={className}
      disabled={resend.isPending || secondsLeft > 0}
      onClick={() => resend.mutate()}
    >
      {resend.isPending && <Loader2 className="animate-spin" />}
      {secondsLeft > 0 ? `Gửi lại sau ${secondsLeft} giây` : 'Gửi lại email xác thực'}
    </Button>
  )
}
