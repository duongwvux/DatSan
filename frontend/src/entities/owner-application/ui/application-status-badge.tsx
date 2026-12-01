import { cn } from '@/shared/lib'
import { Badge } from '@/shared/ui'
import { OWNER_APPLICATION_STATUS_LABEL, type OwnerApplicationStatus } from '../model/types'

export function ApplicationStatusBadge({ status }: { status: OwnerApplicationStatus }) {
  return (
    <Badge
      variant="outline"
      className={cn(
        'font-medium',
        status === 'PENDING' && 'border-warning/40 bg-warning/20 text-foreground',
        status === 'APPROVED' && 'border-success/30 bg-success/15 text-success',
        status === 'REJECTED' && 'border-destructive/30 bg-destructive/10 text-destructive',
      )}
    >
      {OWNER_APPLICATION_STATUS_LABEL[status]}
    </Badge>
  )
}
