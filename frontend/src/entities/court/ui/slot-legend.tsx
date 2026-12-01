import { cn } from '@/shared/lib'
import { SLOT_VIEW, type SlotView } from '../model/labels'

const DEFAULT: SlotView[] = ['AVAILABLE', 'HELD', 'BOOKED', 'BLOCKED', 'PAST', 'CLOSED']

export function SlotLegend({
  items = DEFAULT,
  showSelected = true,
  className,
}: {
  items?: SlotView[]
  showSelected?: boolean
  className?: string
}) {
  return (
    <div className={cn('flex flex-wrap gap-x-4 gap-y-1 text-[0.8125rem] text-muted-foreground', className)}>
      {showSelected && (
        <span className="inline-flex items-center gap-1.5">
          <span
            aria-hidden
            className="size-3 rounded-[2px] bg-slot-selected ring-1 ring-foreground ring-inset"
          />
          Đang chọn
        </span>
      )}
      {items.map((view) => (
        <span key={view} className="inline-flex items-center gap-1.5">
          <span aria-hidden className={cn('size-3 rounded-[2px]', SLOT_VIEW[view].className)} />
          {SLOT_VIEW[view].label}
        </span>
      ))}
    </div>
  )
}
