import { Bar, BarChart, CartesianGrid, Legend, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'
import type { OwnerStatistics } from '@/entities/revenue'
import { dayjs, formatVnd, formatVndShort } from '@/shared/lib'

/**
 * Tổng hóa đơn và tiền thực nhận theo kỳ. Hai series, một trục; màu `--chart-1/2` (đã qua validator dataviz
 * cho nền sáng và tối). Có chú giải + tooltip + bảng số liệu ở trang để không phụ thuộc màu.
 */
export function RevenueChart({ stats }: { stats: OwnerStatistics }) {
  const label = (period: string) =>
    stats.granularity === 'MONTH'
      ? dayjs(period).format('MM/YYYY')
      : stats.granularity === 'WEEK'
        ? `Tuần ${dayjs(period).format('DD/MM')}`
        : dayjs(period).format('DD/MM')
  const data = stats.series.map((point) => ({ ...point, label: label(point.period) }))

  return (
    <div className="h-72 w-full" role="img" aria-label="Biểu đồ tổng hóa đơn và tiền thực nhận theo kỳ">
      <ResponsiveContainer width="100%" height="100%">
        <BarChart data={data} barGap={2} margin={{ top: 8, right: 8, bottom: 0, left: 0 }}>
          <CartesianGrid vertical={false} stroke="var(--border)" />
          <XAxis
            dataKey="label"
            tickLine={false}
            axisLine={false}
            tick={{ fill: 'var(--muted-foreground)', fontSize: 12 }}
            minTickGap={16}
          />
          <YAxis
            tickLine={false}
            axisLine={false}
            width={48}
            tick={{ fill: 'var(--muted-foreground)', fontSize: 12 }}
            tickFormatter={(value: number) => formatVndShort(value)}
          />
          <Tooltip
            cursor={{ fill: 'var(--muted)', opacity: 0.6 }}
            contentStyle={{
              background: 'var(--popover)',
              border: '1px solid var(--border)',
              borderRadius: 6,
              color: 'var(--popover-foreground)',
              fontSize: 13,
            }}
            formatter={(value, name) => [formatVnd(Number(value)), name]}
          />
          <Legend wrapperStyle={{ fontSize: 13, color: 'var(--foreground)' }} />
          <Bar
            dataKey="invoicedAmount"
            name="Tổng hóa đơn"
            fill="var(--chart-2)"
            radius={[4, 4, 0, 0]}
            maxBarSize={28}
          />
          <Bar
            dataKey="actualReceived"
            name="Tiền thực nhận"
            fill="var(--chart-1)"
            radius={[4, 4, 0, 0]}
            maxBarSize={28}
          />
        </BarChart>
      </ResponsiveContainer>
    </div>
  )
}
