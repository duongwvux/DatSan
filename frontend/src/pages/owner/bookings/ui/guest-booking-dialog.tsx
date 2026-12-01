import { useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { courtQueries } from '@/entities/court'
import { GuestBookingForm } from '@/features/guest-booking'
import { TimeSlotGrid, type SlotSelection } from '@/features/select-time-slots'
import { dayjs } from '@/shared/lib'
import { Dialog, DialogContent, DialogDescription, DialogHeader, DialogTitle, Skeleton } from '@/shared/ui'

/** UC-13 — chọn sân con/khung giờ trên lưới rồi nhập thông tin khách. */
export function GuestBookingDialog({
  open,
  onOpenChange,
}: {
  open: boolean
  onOpenChange: (open: boolean) => void
}) {
  const { data: courts } = useQuery({ ...courtQueries.ownerList(), enabled: open })
  const [date, setDate] = useState(() => dayjs().add(1, 'day').format('YYYY-MM-DD'))
  const [selection, setSelection] = useState<SlotSelection | null>(null)
  const visible = (courts ?? []).filter((court) => !court.hidden)

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="max-h-[90dvh] overflow-y-auto sm:max-w-4xl">
        <DialogHeader>
          <DialogTitle>Đặt hộ khách vãng lai</DialogTitle>
          <DialogDescription>
            Đơn được xác nhận ngay, không qua thanh toán và không tính hạn mức của thành viên. Vẫn áp quy tắc
            đặt trước 3 giờ – 30 ngày, 1–4 tiếng.
          </DialogDescription>
        </DialogHeader>
        {!courts ? (
          <Skeleton className="h-48 w-full" />
        ) : (
          <TimeSlotGrid
            courts={visible}
            date={date}
            onDateChange={setDate}
            selection={selection}
            onSelectionChange={setSelection}
          />
        )}
        {selection && (
          <GuestBookingForm
            key={`${selection.courtId}-${selection.startAt}-${selection.endAt}`}
            selection={selection}
            onDone={() => {
              setSelection(null)
              onOpenChange(false)
            }}
          />
        )}
      </DialogContent>
    </Dialog>
  )
}
