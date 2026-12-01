import { cn } from '@/shared/lib'
import { Badge } from '@/shared/ui'
import { BOOKING_STATUS_VIEW } from '../lib/rules'
import type { BookingStatus } from '../model/types'

export function BookingStatusBadge({ status, className }: { status: BookingStatus; className?: string }) {
  const { label, className: tone } = BOOKING_STATUS_VIEW[status]
  return (
    <Badge variant="outline" className={cn('font-medium', tone, className)}>
      {label}
    </Badge>
  )
}
