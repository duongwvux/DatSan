import { cn } from '@/shared/lib'
import { Badge } from '@/shared/ui'
import { CONTENT_STATUS_LABEL, type ContentStatus } from '../model/types'

export function ContentStatusBadge({ status }: { status: ContentStatus }) {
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
      {CONTENT_STATUS_LABEL[status]}
    </Badge>
  )
}
