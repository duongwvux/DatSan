import { useQuery } from '@tanstack/react-query'
import { Store } from 'lucide-react'
import { Link } from 'react-router'
import { ApplicationStatusBadge, ownerApplicationQueries } from '@/entities/owner-application'
import { useCurrentUser } from '@/entities/session'
import { ChangePasswordForm } from '@/features/profile/change-password'
import { EditProfileForm } from '@/features/profile/edit-profile'
import { routes } from '@/shared/config'
import { Badge, Button, Card, CardContent, CardHeader, CardTitle, PageHeader } from '@/shared/ui'

const ROLE_LABEL = { MEMBER: 'Thành viên', OWNER: 'Chủ sân', ADMIN: 'Quản trị viên' } as const

/** UC-03 — quản lý tài khoản. */
export function ProfilePage() {
  const user = useCurrentUser()!
  const application = useQuery({
    ...ownerApplicationQueries.mine(),
    enabled: !user.roles.includes('OWNER'),
    retry: false,
  })

  return (
    <div className="container-page max-w-3xl space-y-8 py-8 sm:py-10">
      <PageHeader
        title="Hồ sơ của tôi"
        description={
          <span className="flex flex-wrap items-center gap-2">
            Mã tài khoản <strong className="text-foreground tabular">{user.accountCode}</strong>
            {user.roles.map((role) => (
              <Badge key={role} variant="secondary">
                {ROLE_LABEL[role]}
              </Badge>
            ))}
          </span>
        }
      />

      <Card>
        <CardHeader>
          <CardTitle>Thông tin cá nhân</CardTitle>
        </CardHeader>
        <CardContent>
          <EditProfileForm user={user} />
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <CardTitle>Đổi mật khẩu</CardTitle>
        </CardHeader>
        <CardContent>
          <ChangePasswordForm />
        </CardContent>
      </Card>

      {!user.roles.includes('OWNER') && (
        <Card>
          <CardContent className="flex flex-col gap-4 sm:flex-row sm:items-center">
            <Store className="size-8 shrink-0 text-court-green" />
            <div className="flex-1 space-y-1">
              <p className="font-semibold">Bạn có sân cho thuê?</p>
              <p className="text-sm text-muted-foreground">Nộp hồ sơ chủ sân để đưa sân lên DatSan.</p>
              {application.data && <ApplicationStatusBadge status={application.data.status} />}
            </div>
            <Button asChild variant="outline">
              <Link to={routes.ownerApplication}>{application.data ? 'Xem hồ sơ' : 'Nộp hồ sơ'}</Link>
            </Button>
          </CardContent>
        </Card>
      )}
    </div>
  )
}
