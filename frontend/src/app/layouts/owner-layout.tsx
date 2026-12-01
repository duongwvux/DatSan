import {
  CalendarDays,
  ClipboardList,
  HandCoins,
  LayoutDashboard,
  LayoutGrid,
  LineChart,
  MapPinned,
  Megaphone,
  ReceiptText,
  Tags,
  UserX,
} from 'lucide-react'
import { Outlet } from 'react-router'
import { DashboardShell, type DashboardNavItem } from '@/widgets/dashboard-shell'
import { routes } from '@/shared/config'

const NAV: DashboardNavItem[] = [
  { to: routes.owner.root, label: 'Tổng quan', icon: LayoutDashboard, end: true },
  { to: routes.owner.venue, label: 'Địa điểm', icon: MapPinned },
  { to: routes.owner.courts, label: 'Sân con', icon: LayoutGrid },
  { to: routes.owner.pricing, label: 'Bảng giá & khóa lịch', icon: Tags },
  { to: routes.owner.bookings, label: 'Đơn đặt', icon: ClipboardList },
  { to: routes.owner.schedule, label: 'Lịch tuần', icon: CalendarDays },
  { to: routes.owner.refunds, label: 'Hoàn tiền', icon: HandCoins },
  { to: routes.owner.statistics, label: 'Doanh thu & hoa hồng', icon: LineChart },
  { to: routes.owner.statements, label: 'Sao kê & nộp phí', icon: ReceiptText },
  { to: routes.owner.blacklist, label: 'Danh sách đen', icon: UserX },
  { to: routes.owner.offers, label: 'Ưu đãi & thông báo', icon: Megaphone },
]

export function OwnerLayout() {
  return (
    <DashboardShell title="Chủ sân" nav={NAV}>
      <Outlet />
    </DashboardShell>
  )
}
