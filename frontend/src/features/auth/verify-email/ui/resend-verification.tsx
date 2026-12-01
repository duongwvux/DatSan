import { useMutation } from '@tanstack/react-query'
import { Loader2 } from 'lucide-react'
import { useState, type FormEvent } from 'react'
import { toast } from 'sonner'
import { sessionApi } from '@/entities/session'
import { errorMessage } from '@/shared/api'
import { Button, Input, Label } from '@/shared/ui'

/** Q01 — gửi lại link xác thực (POST /auth/email-verification-requests). Luôn báo cùng một thông điệp. */
export function ResendVerification({
  defaultEmail = '',
  compact,
}: {
  defaultEmail?: string
  compact?: boolean
}) {
  const [email, setEmail] = useState(defaultEmail)
  const resend = useMutation({
    mutationFn: () => sessionApi.requestEmailVerification(email.trim().toLowerCase()),
    onSuccess: () =>
      toast.success('Nếu email chưa được xác thực, link mới đã được gửi. Link có hiệu lực 24 giờ.'),
    onError: (error) => toast.error(errorMessage(error)),
  })

  const submit = (event: FormEvent) => {
    event.preventDefault()
    if (email.trim()) resend.mutate()
  }

  if (compact) {
    return (
      <Button
        variant="outline"
        size="sm"
        disabled={resend.isPending || !email}
        onClick={() => resend.mutate()}
      >
        {resend.isPending && <Loader2 className="animate-spin" />}
        Gửi lại link xác thực
      </Button>
    )
  }

  return (
    <form onSubmit={submit} className="space-y-2">
      <Label htmlFor="resend-email">Chưa nhận được email?</Label>
      <div className="flex gap-2">
        <Input
          id="resend-email"
          type="email"
          value={email}
          onChange={(event) => setEmail(event.target.value)}
          placeholder="Email đã đăng ký"
        />
        <Button type="submit" variant="outline" disabled={resend.isPending || !email.trim()}>
          {resend.isPending && <Loader2 className="animate-spin" />}
          Gửi lại
        </Button>
      </div>
    </form>
  )
}
