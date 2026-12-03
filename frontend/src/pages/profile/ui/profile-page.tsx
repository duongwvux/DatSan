import { useQuery } from '@tanstack/react-query'
import { KeyRound, MailWarning, Store } from 'lucide-react'
import { Link } from 'react-router'
import { toast } from 'sonner'
import { ApplicationStatusBadge, ownerApplicationQueries } from '@/entities/owner-application'
import { sessionQueries, useCurrentUser, type CurrentUser, type Role } from '@/entities/session'
import { ChangePasswordForm } from '@/features/auth/change-password'
import { ResendVerificationButton } from '@/features/auth/verify-email'
import { EditProfileForm } from '@/features/profile/edit-profile'
import { routes } from '@/shared/config'
import { Badge, Button, Card, CardContent, CardHeader, CardTitle, PageHeader, Skeleton } from '@/shared/ui'

const ROLE_LABEL: Record<Role, string> = { MEMBER: 'Thành viên', OWNER: 'Chủ sân', ADMIN: 'Quản trị viên' }

/** UC-03 — quản lý tài khoản: hồ sơ, xác thực email, đổi mật khẩu (ẩn với tài khoản chỉ có Google). */
export function ProfilePage() {
  const user = useCurrentUser()
  if (!user) return null
  return <Profile user={user} />
}

function Profile({ user }: { user: CurrentUser }) {
  const signInMethods = useQuery(sessionQueries.signInMethods(user.id))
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

      {!user.emailVerified && (
        <Card>
          <CardContent className="flex flex-col gap-4 sm:flex-row sm:items-center">
            <MailWarning className="size-8 shrink-0 text-warning" />
            <p className="flex-1 text-sm">
              Email <strong>{user.email}</strong> chưa được xác thực. Mở link trong email chúng tôi đã gửi,
              hoặc nhận link mới. Cần xác thực email trước khi đặt sân.
            </p>
            <ResendVerificationButton email={user.email} />
          </CardContent>
        </Card>
      )}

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
          <CardTitle>{signInMethods.data?.hasPassword === false ? 'Mật khẩu' : 'Đổi mật khẩu'}</CardTitle>
        </CardHeader>
        <CardContent>
          {signInMethods.isPending ? (
            <Skeleton className="h-40 w-full" />
          ) : signInMethods.data?.hasPassword === false ? (
            <p className="flex items-start gap-3 text-sm">
              <KeyRound className="mt-0.5 size-5 shrink-0 text-muted-foreground" />
              Tài khoản này đăng nhập bằng Google nên không có mật khẩu DatSan. Bạn tiếp tục dùng nút “Tiếp
              tục với Google”.
            </p>
          ) : (
            // Không tải được thông tin thì vẫn hiện form; backend kiểm tra mật khẩu hiện tại.
            <>
              <p className="mb-4 text-sm text-muted-foreground">
                Sau khi đổi, bạn sẽ được đăng xuất khỏi mọi thiết bị và đăng nhập lại bằng mật khẩu mới.
              </p>
              <ChangePasswordForm
                onSuccess={() => toast.success('Đã đổi mật khẩu. Bạn đăng nhập lại bằng mật khẩu mới nhé.')}
              />
            </>
          )}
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
