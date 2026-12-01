import type { PriceRuleKind, SlotStatus } from './types'

export const PRICE_RULE_KIND_LABEL: Record<PriceRuleKind, string> = {
  DEFAULT: 'Mặc định',
  WEEKDAY: 'Theo thứ',
  HOLIDAY: 'Ngày lễ',
}

/** Nhãn và màu (token `slot-*`) cho từng trạng thái ô lịch; `PAST` do frontend tính. */
export type SlotView = SlotStatus | 'PAST'

export const SLOT_VIEW: Record<SlotView, { label: string; className: string }> = {
  AVAILABLE: { label: 'Trống', className: 'border border-input bg-slot-available' },
  HELD: { label: 'Đang được giữ', className: 'bg-slot-held' },
  BOOKED: { label: 'Đã đặt', className: 'bg-slot-booked' },
  PAST: { label: 'Đã qua', className: 'bg-slot-past' },
  BLOCKED: { label: 'Tạm khóa', className: 'bg-slot-blocked' },
  CLOSED: { label: 'Ngoài giờ mở cửa', className: 'bg-slot-closed opacity-60' },
}
