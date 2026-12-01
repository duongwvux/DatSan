import { AlertTriangle, ChevronLeft, ChevronRight, Loader2, Star } from 'lucide-react'
import type { ComponentProps, ReactNode } from 'react'
import { cn } from '@/shared/lib/cn'
import { Button } from './button'
import { Label } from './label'

/* ---------- Trường form: nhãn + nội dung + lỗi ---------- */

export function FormField({
  label,
  htmlFor,
  error,
  hint,
  required,
  className,
  children,
}: {
  label: ReactNode
  htmlFor?: string
  error?: string
  hint?: ReactNode
  required?: boolean
  className?: string
  children: ReactNode
}) {
  return (
    <div className={cn('space-y-2', className)}>
      <Label htmlFor={htmlFor}>
        {label}
        {required && (
          <span aria-hidden className="text-destructive">
            *
          </span>
        )}
      </Label>
      {children}
      {error ? (
        <p className="text-sm text-destructive">{error}</p>
      ) : (
        hint && <p className="text-sm text-muted-foreground">{hint}</p>
      )}
    </div>
  )
}

/** Ô báo lỗi chung của form (lỗi không gắn với trường). */
export function FormAlert({ children, tone = 'error' }: { children: ReactNode; tone?: 'error' | 'info' }) {
  return (
    <p
      role={tone === 'error' ? 'alert' : 'status'}
      className={cn(
        'rounded-md px-3 py-2 text-sm',
        tone === 'error' ? 'bg-destructive/10 text-destructive' : 'bg-muted text-foreground',
      )}
    >
      {children}
    </p>
  )
}

/** Thẻ select HTML gốc có style như Input — gọn cho form react-hook-form. */
export function NativeSelect({ className, ...props }: ComponentProps<'select'>) {
  return (
    <select
      className={cn(
        'h-9 w-full min-w-0 rounded-md border border-input bg-transparent px-3 text-base shadow-xs outline-none focus-visible:border-ring focus-visible:ring-[3px] focus-visible:ring-ring/50 aria-invalid:border-destructive md:text-sm dark:bg-input/30',
        className,
      )}
      {...props}
    />
  )
}

/* ---------- Trạng thái tải / lỗi ---------- */

export function Spinner({ className, label = 'Đang tải' }: { className?: string; label?: string }) {
  return <Loader2 className={cn('size-6 animate-spin text-muted-foreground', className)} aria-label={label} />
}

export function ErrorState({
  title = 'Không tải được dữ liệu',
  description = 'Vui lòng kiểm tra kết nối rồi thử lại.',
  onRetry,
  className,
}: {
  title?: string
  description?: ReactNode
  onRetry?: () => void
  className?: string
}) {
  return (
    <div
      role="alert"
      className={cn(
        'flex flex-col items-center justify-center gap-3 rounded-md border border-dashed px-6 py-12 text-center',
        className,
      )}
    >
      <AlertTriangle className="size-6 text-destructive" />
      <p className="font-semibold">{title}</p>
      <p className="max-w-md text-sm text-muted-foreground">{description}</p>
      {onRetry && (
        <Button variant="outline" onClick={onRetry}>
          Thử lại
        </Button>
      )}
    </div>
  )
}

/* ---------- Phân trang (page từ 0) ---------- */

export function Pagination({
  page,
  totalPages,
  onChange,
  className,
}: {
  page: number
  totalPages: number
  onChange: (page: number) => void
  className?: string
}) {
  if (totalPages <= 1) return null
  return (
    <nav aria-label="Phân trang" className={cn('flex items-center justify-center gap-3', className)}>
      <Button
        variant="outline"
        size="icon"
        aria-label="Trang trước"
        disabled={page <= 0}
        onClick={() => onChange(page - 1)}
      >
        <ChevronLeft />
      </Button>
      <span className="text-sm tabular">
        Trang {page + 1} / {totalPages}
      </span>
      <Button
        variant="outline"
        size="icon"
        aria-label="Trang sau"
        disabled={page >= totalPages - 1}
        onClick={() => onChange(page + 1)}
      >
        <ChevronRight />
      </Button>
    </nav>
  )
}

/* ---------- Số sao ---------- */

export function StarRating({
  value,
  onChange,
  size = 'md',
  className,
}: {
  value: number
  onChange?: (value: number) => void
  size?: 'sm' | 'md' | 'lg'
  className?: string
}) {
  const icon = { sm: 'size-3.5', md: 'size-5', lg: 'size-7' }[size]
  if (!onChange) {
    return (
      <span className={cn('inline-flex gap-0.5', className)} aria-label={`${value} trên 5 sao`}>
        {[1, 2, 3, 4, 5].map((star) => (
          <Star
            key={star}
            aria-hidden
            className={cn(icon, star <= Math.round(value) ? 'fill-current' : 'text-muted-foreground/40')}
          />
        ))}
      </span>
    )
  }
  return (
    <span role="radiogroup" aria-label="Chọn số sao" className={cn('inline-flex gap-1', className)}>
      {[1, 2, 3, 4, 5].map((star) => (
        <button
          key={star}
          type="button"
          role="radio"
          aria-checked={value === star}
          aria-label={`${star} sao`}
          onClick={() => onChange(star)}
          className="rounded-sm focus-visible:ring-2 focus-visible:ring-ring focus-visible:outline-none"
        >
          <Star className={cn(icon, star <= value ? 'fill-current' : 'text-muted-foreground/40')} />
        </button>
      ))}
    </span>
  )
}

/* ---------- Ô số liệu ---------- */

export function StatTile({
  label,
  value,
  hint,
  className,
}: {
  label: ReactNode
  value: ReactNode
  hint?: ReactNode
  className?: string
}) {
  return (
    <div className={cn('rounded-md border bg-card p-4', className)}>
      <p className="text-sm text-muted-foreground">{label}</p>
      <p className="mt-1 text-2xl font-semibold tabular">{value}</p>
      {hint && <p className="mt-1 text-xs text-muted-foreground">{hint}</p>}
    </div>
  )
}

/* ---------- Danh sách mô tả 2 cột ---------- */

export function DetailList({ items, className }: { items: Array<[ReactNode, ReactNode]>; className?: string }) {
  return (
    <dl className={cn('grid grid-cols-[minmax(7rem,auto)_1fr] gap-x-4 gap-y-2 text-sm', className)}>
      {items.map(([term, value], index) => (
        <div key={index} className="contents">
          <dt className="text-muted-foreground">{term}</dt>
          <dd className="min-w-0 font-medium break-words">{value}</dd>
        </div>
      ))}
    </dl>
  )
}
