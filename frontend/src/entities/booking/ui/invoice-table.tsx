import { formatTime, formatVnd } from '@/shared/lib'
import type { Invoice } from '../model/types'

/** Hóa đơn: các đoạn giá, giảm giá và tổng. */
export function InvoiceTable({ invoice }: { invoice: Invoice }) {
  return (
    <div className="space-y-2 text-sm">
      {invoice.lines && invoice.lines.length > 0 && (
        <ul className="space-y-1">
          {invoice.lines.map((line) => (
            <li key={line.startAt} className="flex justify-between gap-4">
              <span className="text-muted-foreground">
                {formatTime(line.startAt)}–{formatTime(line.endAt)} · {line.label} (
                {formatVnd(line.pricePerHour)}/giờ)
              </span>
              <span className="tabular">{formatVnd(line.amount)}</span>
            </li>
          ))}
        </ul>
      )}
      <div className="flex justify-between gap-4 border-t pt-2">
        <span className="text-muted-foreground">Tạm tính</span>
        <span className="tabular">{formatVnd(invoice.subtotalAmount)}</span>
      </div>
      {invoice.discountAmount > 0 && (
        <div className="flex justify-between gap-4">
          <span className="text-muted-foreground">
            Giảm giá {invoice.discountCode && `(${invoice.discountCode})`}
          </span>
          <span className="text-success tabular">−{formatVnd(invoice.discountAmount)}</span>
        </div>
      )}
      <div className="flex justify-between gap-4 text-base font-semibold">
        <span>Tổng cộng</span>
        <span className="tabular">{formatVnd(invoice.totalAmount)}</span>
      </div>
    </div>
  )
}
