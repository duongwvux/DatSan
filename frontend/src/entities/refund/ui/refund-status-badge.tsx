import { cn } from '@/shared/lib'
import { Badge } from '@/shared/ui'
import { REFUND_STATUS_LABEL } from '../model/labels'
import type { Refund } from '../model/types'

export function RefundStatusBadge({ refund }: { refund: Pick<Refund, 'status' | 'escalatedAt'> }) {
  const escalated = refund.escalatedAt && refund.status !== 'COMPLETED'
  return (
    <Badge
      variant="outline"
      className={cn(
        'font-medium',
        refund.status === 'COMPLETED' && 'border-success/30 bg-success/15 text-success',
        refund.status === 'OWNER_CONFIRMED' && 'border-court-blue/30 bg-court-blue/10 text-court-blue',
        refund.status === 'PENDING' && 'border-warning/40 bg-warning/20 text-foreground',
        escalated && 'border-destructive/30 bg-destructive/10 text-destructive',
      )}
    >
      {escalated ? 'Quá hạn, quản trị viên đang xử lý' : REFUND_STATUS_LABEL[refund.status]}
    </Badge>
  )
}
