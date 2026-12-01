import { FileCheck2, FileWarning, Megaphone, ShieldAlert, Users } from 'lucide-react'
import { Outlet } from 'react-router'
import { DashboardShell, type DashboardNavItem } from '@/widgets/dashboard-shell'
import { routes } from '@/shared/config'

const NAV: DashboardNavItem[] = [
  { to: routes.admin.ownerApplications, label: 'Duyệt chủ sân', icon: FileCheck2 },
  { to: routes.admin.users, label: 'Người dùng', icon: Users },
  { to: routes.admin.refunds, label: 'Hoàn tiền quá hạn', icon: ShieldAlert },
  { to: routes.admin.content, label: 'Duyệt ưu đãi & thông báo', icon: Megaphone },
  { to: routes.admin.reports, label: 'Báo cáo', icon: FileWarning },
]

export function AdminLayout() {
  return (
    <DashboardShell title="Quản trị" nav={NAV}>
      <Outlet />
    </DashboardShell>
  )
}
