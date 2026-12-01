import { useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { statisticsQueries, type OwnerStatistics } from '@/entities/revenue'
import { BOOKING_STATUS_VIEW } from '@/entities/booking'
import { OwnerVenueGuard } from '@/widgets/owner-venue-guard'
import { dayjs, formatDate, formatDateTime, formatVnd } from '@/shared/lib'
import { ErrorState, Input, Label, NativeSelect, PageHeader, Skeleton, StatTile } from '@/shared/ui'
import { RevenueChart } from './revenue-chart'

const RANGES = [
  { value: '7', label: '7 ngày qua' },
  { value: '30', label: '30 ngày qua' },
  { value: '90', label: '90 ngày qua' },
]

const percent = (value: number) => `${(value * 100).toFixed(1).replace('.', ',')}%`

/** UC-16 — doanh thu, tỷ lệ lấp đầy, tỷ lệ hủy, hoa hồng 30% theo tháng (GET /owner/statistics, /owner/commissions). */
export function OwnerStatisticsPage() {
  const [days, setDays] = useState('30')
  const [granularity, setGranularity] = useState<OwnerStatistics['granularity']>('DAY')
  const [month, setMonth] = useState(() => dayjs().format('YYYY-MM'))
  const to = dayjs().format('YYYY-MM-DD')
  const from = dayjs()
    .subtract(Number(days) - 1, 'day')
    .format('YYYY-MM-DD')

  return (
    <OwnerVenueGuard>
      {() => (
        <div className="space-y-8">
          <PageHeader
            title="Doanh thu và hoa hồng"
            description="Chỉ tính đơn đã xác nhận, đã chơi hoặc vắng mặt."
          />
          <div className="flex flex-wrap items-end gap-4">
            <div className="space-y-2">
              <Label htmlFor="stats-range">Khoảng thời gian</Label>
              <NativeSelect id="stats-range" value={days} onChange={(event) => setDays(event.target.value)}>
                {RANGES.map((range) => (
                  <option key={range.value} value={range.value}>
                    {range.label}
                  </option>
                ))}
              </NativeSelect>
            </div>
            <div className="space-y-2">
              <Label htmlFor="stats-granularity">Gộp theo</Label>
              <NativeSelect
                id="stats-granularity"
                value={granularity}
                onChange={(event) => setGranularity(event.target.value as OwnerStatistics['granularity'])}
              >
                <option value="DAY">Ngày</option>
                <option value="WEEK">Tuần</option>
                <option value="MONTH">Tháng</option>
              </NativeSelect>
            </div>
          </div>
          <StatsBlock from={from} to={to} granularity={granularity} />
          <CommissionBlock month={month} onMonthChange={setMonth} />
        </div>
      )}
    </OwnerVenueGuard>
  )
}

function StatsBlock({
  from,
  to,
  granularity,
}: {
  from: string
  to: string
  granularity: OwnerStatistics['granularity']
}) {
  const { data, isPending, isError, refetch } = useQuery(statisticsQueries.owner({ from, to, granularity }))
  if (isError) return <ErrorState onRetry={() => void refetch()} />
  if (isPending) return <Skeleton className="h-96 w-full" />

  return (
    <section className="space-y-6" aria-label="Số liệu theo khoảng thời gian">
      <p className="text-sm text-muted-foreground">
        Từ {formatDate(data.from)} đến {formatDate(data.to)}
      </p>
      <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
        <StatTile
          label="Tổng hóa đơn"
          value={formatVnd(data.totalInvoiced)}
          hint={`${data.bookingCount} đơn`}
        />
        <StatTile
          label="Tiền thực nhận"
          value={formatVnd(data.actualReceived)}
          hint="Đơn đã chơi / vắng mặt"
        />
        <StatTile label="Tiền đã hoàn" value={formatVnd(data.refundedAmount)} />
        <StatTile label="Hoa hồng phải nộp (30%)" value={formatVnd(data.commissionDue)} />
        <StatTile
          label="Tỷ lệ lấp đầy"
          value={percent(data.occupancyRate)}
          hint="Phút đã bán / phút mở cửa"
        />
        <StatTile
          label="Tỷ lệ hủy"
          value={percent(data.cancellationRate)}
          hint={`${data.cancelledCount} đơn hủy`}
        />
      </div>
      <div className="rounded-md border bg-card p-4">
        <RevenueChart stats={data} />
      </div>
      <details className="rounded-md border bg-card">
        <summary className="cursor-pointer px-4 py-3 text-sm font-medium">Xem dạng bảng</summary>
        <div className="overflow-x-auto">
          <table className="w-full text-sm">
            <thead className="bg-muted/50 text-left">
              <tr>
                <th className="px-3 py-2 font-medium">Kỳ</th>
                <th className="px-3 py-2 text-right font-medium">Số đơn</th>
                <th className="px-3 py-2 text-right font-medium">Tổng hóa đơn</th>
                <th className="px-3 py-2 text-right font-medium">Thực nhận</th>
              </tr>
            </thead>
            <tbody>
              {data.series.map((point) => (
                <tr key={point.period} className="border-t">
                  <td className="px-3 py-2">{formatDate(point.period)}</td>
                  <td className="px-3 py-2 text-right tabular">{point.bookingCount}</td>
                  <td className="px-3 py-2 text-right tabular">{formatVnd(point.invoicedAmount)}</td>
                  <td className="px-3 py-2 text-right tabular">{formatVnd(point.actualReceived)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </details>
    </section>
  )
}

function CommissionBlock({
  month,
  onMonthChange,
}: {
  month: string
  onMonthChange: (month: string) => void
}) {
  const { data, isPending, isError, refetch } = useQuery(statisticsQueries.commissions(month))
  return (
    <section className="space-y-4" aria-labelledby="commission-title">
      <div className="flex flex-wrap items-end justify-between gap-4">
        <h2 id="commission-title" className="text-xl font-semibold">
          Hoa hồng theo tháng
        </h2>
        <div className="space-y-2">
          <Label htmlFor="commission-month">Tháng</Label>
          <Input
            id="commission-month"
            type="month"
            value={month}
            max={dayjs().format('YYYY-MM')}
            onChange={(event) => event.target.value && onMonthChange(event.target.value)}
          />
        </div>
      </div>
      {isError ? (
        <ErrorState onRetry={() => void refetch()} />
      ) : isPending ? (
        <Skeleton className="h-40 w-full" />
      ) : (
        <>
          <div className="grid gap-3 sm:grid-cols-2">
            <StatTile label="Tiền thực nhận trong tháng" value={formatVnd(data.totalReceived)} />
            <StatTile
              label={`Hoa hồng (${Math.round(data.rate * 100)}%)`}
              value={formatVnd(data.totalCommission)}
            />
          </div>
          {data.lines.length === 0 ? (
            <p className="text-sm text-muted-foreground">Chưa có đơn tính hoa hồng trong tháng này.</p>
          ) : (
            <div className="overflow-x-auto rounded-md border">
              <table className="w-full text-sm">
                <thead className="bg-muted/50 text-left">
                  <tr>
                    <th className="px-3 py-2 font-medium">Mã đơn</th>
                    <th className="px-3 py-2 font-medium">Kết thúc</th>
                    <th className="px-3 py-2 font-medium">Kết quả</th>
                    <th className="px-3 py-2 text-right font-medium">Thực nhận</th>
                    <th className="px-3 py-2 text-right font-medium">Hoa hồng</th>
                  </tr>
                </thead>
                <tbody>
                  {data.lines.map((line) => (
                    <tr key={line.bookingId} className="border-t">
                      <td className="px-3 py-2 tabular">{line.bookingCode}</td>
                      <td className="px-3 py-2">{formatDateTime(line.endAt)}</td>
                      <td className="px-3 py-2">{BOOKING_STATUS_VIEW[line.status].label}</td>
                      <td className="px-3 py-2 text-right tabular">{formatVnd(line.actualReceived)}</td>
                      <td className="px-3 py-2 text-right tabular">{formatVnd(line.commission)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </>
      )}
    </section>
  )
}
