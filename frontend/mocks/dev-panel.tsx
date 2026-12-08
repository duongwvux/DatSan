import { useQueryClient } from '@tanstack/react-query'
import { FlaskConical, X } from 'lucide-react'
import { useState } from 'react'
import { Button } from '@/shared/ui'
import { db, persist, resetDb } from './db'
import { tick } from './logic'
import { mockSession } from './utils'
import { HOUR, MINUTE, iso } from './time'

/**
 * Bảng công cụ demo — chỉ hiện khi bật mock. Giúp trình bày các nhánh phụ thuộc thời gian
 * (hết giữ chỗ, thanh toán VNPAY, chốt kết quả sau giờ chơi) mà không phải chờ thật.
 */
export function MockDevPanel() {
  const queryClient = useQueryClient()
  const [open, setOpen] = useState(false)
  const [autoPay, setAutoPay] = useState(db.settings.autoPay)
  const [message, setMessage] = useState<string | null>(null)

  const run = (label: string, action: () => boolean | void) => {
    const ok = action() !== false
    tick()
    persist()
    void queryClient.invalidateQueries()
    setMessage(ok ? `Đã: ${label}` : 'Không tìm thấy đơn phù hợp')
  }

  const latest = (statuses: string[], mine = true) => {
    const userId = mockSession.userId()
    return [...db.bookings]
      .filter((booking) => statuses.includes(booking.status) && (!mine || booking.memberId === userId))
      .sort((a, b) => b.createdAt.localeCompare(a.createdAt))[0]
  }

  if (!open) {
    return (
      <button
        type="button"
        onClick={() => setOpen(true)}
        className="fixed right-4 bottom-4 z-50 grid size-11 place-items-center rounded-full border bg-card shadow-lg"
        aria-label="Mở công cụ demo"
      >
        <FlaskConical className="size-5" />
      </button>
    )
  }

  return (
    <div className="fixed right-4 bottom-4 z-50 w-80 space-y-3 rounded-md border bg-card p-4 text-sm shadow-lg">
      <div className="flex items-center justify-between">
        <p className="font-semibold">Công cụ demo (mock API)</p>
        <Button variant="ghost" size="icon-sm" onClick={() => setOpen(false)} aria-label="Đóng">
          <X />
        </Button>
      </div>
      <label className="flex items-center gap-2">
        <input
          type="checkbox"
          checked={autoPay}
          onChange={(event) => {
            db.settings.autoPay = event.target.checked
            setAutoPay(event.target.checked)
            persist()
          }}
        />
        Tự giả lập thanh toán VNPAY thành công sau {db.settings.autoPaySeconds} giây
      </label>
      <div className="grid gap-2">
        <Button
          variant="outline"
          size="sm"
          onClick={() =>
            run('thanh toán đơn đang giữ chỗ', () => {
              const booking = latest(['HOLD', 'PAYMENT_GRACE'])
              if (!booking) return false
              booking.autoPayAt = Date.now() - 1
              db.settings.autoPay = true
              setAutoPay(true)
            })
          }
        >
          Thanh toán ngay cho đơn đang giữ
        </Button>
        <Button
          variant="outline"
          size="sm"
          onClick={() =>
            run('hết 5 phút giữ chỗ', () => {
              const booking = latest(['HOLD'])
              if (!booking) return false
              booking.autoPayAt = null
              booking.holdExpiresAt = iso(Date.now() - 1000)
              booking.graceExpiresAt = iso(Date.now() + 90_000)
            })
          }
        >
          Cho đơn đang giữ hết 5 phút
        </Button>
        <Button
          variant="outline"
          size="sm"
          onClick={() =>
            run('hết 90 giây đối soát', () => {
              const booking = latest(['HOLD', 'PAYMENT_GRACE'])
              if (!booking) return false
              booking.autoPayAt = null
              booking.holdExpiresAt = iso(Date.now() - 2000)
              booking.graceExpiresAt = iso(Date.now() - 1000)
            })
          }
        >
          Cho đơn đang giữ hết hạn hẳn
        </Button>
        <Button
          variant="outline"
          size="sm"
          onClick={() =>
            run('đưa đơn đã xác nhận về sau giờ chơi', () => {
              const booking = latest(['CONFIRMED'], false)
              if (!booking) return false
              const length = new Date(booking.endAt).getTime() - new Date(booking.startAt).getTime()
              const end = Math.floor((Date.now() - 30 * MINUTE) / (30 * MINUTE)) * 30 * MINUTE
              booking.startAt = iso(end - length)
              booking.endAt = iso(end)
              booking.resultReminded = false
            })
          }
        >
          Tua đơn đã xác nhận mới nhất tới sau giờ chơi
        </Button>
        <Button
          variant="outline"
          size="sm"
          onClick={() =>
            run('cho khoản hoàn quá hạn', () => {
              const refund = [...db.refunds]
                .reverse()
                .find((item) => item.status !== 'COMPLETED' && !item.escalatedAt)
              if (!refund) return false
              refund.dueAt = iso(Date.now() - HOUR)
            })
          }
        >
          Cho khoản hoàn gần nhất quá hạn
        </Button>
        <Button
          variant="destructive"
          size="sm"
          onClick={() => {
            resetDb()
            void queryClient.invalidateQueries()
            setMessage('Đã đặt lại dữ liệu demo')
          }}
        >
          Đặt lại dữ liệu demo
        </Button>
      </div>
      {message && <p className="text-muted-foreground">{message}</p>}
      <p className="text-xs text-muted-foreground">
        Link xác thực email / đặt lại mật khẩu được in ra Console.
      </p>
    </div>
  )
}
