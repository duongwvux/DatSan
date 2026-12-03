import { LockKeyhole, MailWarning } from 'lucide-react'
import { useState } from 'react'
import { Link, useLocation } from 'react-router'
import { useCurrentUser, useSessionStore } from '@/entities/session'
import type { VenueDetail } from '@/entities/venue'
import { BookingCheckout } from '@/features/create-booking'
import { TimeSlotGrid, type SlotSelection } from '@/features/select-time-slots'
import { ResendVerificationButton } from '@/features/auth/verify-email'
import { routes } from '@/shared/config'
import { dayjs } from '@/shared/lib'
import { Button, Skeleton } from '@/shared/ui'

/** Khối đặt sân ở trang chi tiết: khách thấy lời mời đăng nhập (Q09), chưa xác thực email thì bị chặn (Q01). */
export function BookingSection({ venue }: { venue: VenueDetail }) {
  const location = useLocation()
  const status = useSessionStore((state) => state.status)
  const user = useCurrentUser()
  // Mặc định ngày mai nếu đã muộn (không còn kịp mốc đặt trước 3 giờ trong hôm nay).
  const [date, setDate] = useState(() =>
    dayjs().hour() >= 19 ? dayjs().add(1, 'day').format('YYYY-MM-DD') : dayjs().format('YYYY-MM-DD'),
  )
  const [selection, setSelection] = useState<SlotSelection | null>(null)

  if (status === 'unknown') return <Skeleton className="h-64 w-full" />

  if (!user) {
    return (
      <div className="flex flex-col items-start gap-4 rounded-md border border-dashed p-6 sm:flex-row sm:items-center">
        <LockKeyhole className="size-8 shrink-0 text-muted-foreground" />
        <div className="flex-1 space-y-1">
          <p className="font-semibold">Đăng nhập để xem giờ trống và đặt sân</p>
          <p className="text-sm text-muted-foreground">
            Lịch trống theo thời gian thực chỉ hiển thị cho thành viên. Tạo tài khoản miễn phí trong một phút.
          </p>
        </div>
        <div className="flex gap-2">
          <Button asChild variant="outline">
            <Link to={routes.register}>Đăng ký</Link>
          </Button>
          <Button asChild>
            <Link to={routes.login} state={{ from: location.pathname }}>
              Đăng nhập
            </Link>
          </Button>
        </div>
      </div>
    )
  }

  if (venue.courts.length === 0) {
    return <p className="text-sm text-muted-foreground">Sân chưa mở đặt trực tuyến.</p>
  }

  return (
    <div className="space-y-6">
      <TimeSlotGrid
        courts={venue.courts}
        date={date}
        onDateChange={setDate}
        selection={selection}
        onSelectionChange={setSelection}
      />
      {!user.emailVerified ? (
        <div className="flex flex-col gap-3 rounded-md border border-warning/40 bg-warning/10 p-4 sm:flex-row sm:items-center">
          <MailWarning className="size-6 shrink-0" />
          <p className="flex-1 text-sm">
            Bạn cần xác thực email trước khi đặt sân. Hãy mở link trong email đã gửi.
          </p>
          <ResendVerificationButton email={user.email} size="sm" />
        </div>
      ) : selection ? (
        <BookingCheckout
          key={`${selection.courtId}-${selection.startAt}-${selection.endAt}`}
          selection={selection}
          venueName={venue.name}
          user={user}
          onReset={() => setSelection(null)}
        />
      ) : (
        <p className="text-sm text-muted-foreground">
          Bấm vào các ô trống liền nhau trên cùng một sân để chọn giờ (1–4 tiếng, đặt trước ít nhất 3 tiếng).
        </p>
      )}
    </div>
  )
}
