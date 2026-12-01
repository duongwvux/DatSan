import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { Link } from 'react-router'
import { ApplicationStatusBadge, ownerApplicationQueries } from '@/entities/owner-application'
import { useCurrentUser } from '@/entities/session'
import { OwnerApplicationForm } from '@/features/owner-application/submit'
import { isApiError } from '@/shared/api'
import { routes } from '@/shared/config'
import { formatDateTime } from '@/shared/lib'
import { Button, Card, CardContent, DetailList, ErrorState, PageHeader, Skeleton } from '@/shared/ui'

/**
 * UC-04 — nộp hồ sơ chủ sân và xem trạng thái (GET /owner-applications/me).
 * Q15: chỉ cho nộp mới khi không có hồ sơ đang chờ duyệt.
 */
export function OwnerApplicationPage() {
  const user = useCurrentUser()!
  const queryClient = useQueryClient()
  const [applying, setApplying] = useState(false)
  const mine = useQuery({ ...ownerApplicationQueries.mine(), retry: false })
  const notFound = isApiError(mine.error, 'RESOURCE_NOT_FOUND')

  if (user.roles.includes('OWNER')) {
    return (
      <div className="container-page max-w-3xl space-y-6 py-10">
        <PageHeader title="Hồ sơ chủ sân" description="Tài khoản của bạn đã là chủ sân." />
        <Button asChild>
          <Link to={routes.owner.root}>Vào trang quản lý sân</Link>
        </Button>
      </div>
    )
  }

  if (mine.isPending) {
    return (
      <div className="container-page max-w-3xl space-y-4 py-10">
        <Skeleton className="h-10 w-1/2" />
        <Skeleton className="h-40 w-full" />
      </div>
    )
  }

  if (mine.isError && !notFound) {
    return (
      <div className="container-page max-w-3xl py-10">
        <ErrorState onRetry={() => void mine.refetch()} />
      </div>
    )
  }

  const application = mine.data
  const canApply = !application || application.status === 'REJECTED'

  return (
    <div className="container-page max-w-3xl space-y-8 py-8 sm:py-10">
      <PageHeader
        title="Đăng ký làm chủ sân"
        description="Quản trị viên xem xét hồ sơ, được duyệt là bạn có trang quản lý địa điểm của mình."
      />

      {application && !applying && (
        <Card>
          <CardContent className="space-y-4">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <p className="text-lg font-semibold">{application.proposedVenueName}</p>
              <ApplicationStatusBadge status={application.status} />
            </div>
            <DetailList
              items={[
                ['Địa chỉ', application.proposedVenueAddress],
                ['Hộ kinh doanh', application.businessName],
                ['Ngày nộp', formatDateTime(application.submittedAt)],
                ...(application.decidedAt
                  ? [['Ngày xử lý', formatDateTime(application.decidedAt)] as [string, string]]
                  : []),
                ...(application.rejectionReason
                  ? [['Lý do từ chối', application.rejectionReason] as [string, string]]
                  : []),
              ]}
            />
            {application.status === 'PENDING' && (
              <p className="text-sm text-muted-foreground">
                Hồ sơ đang chờ duyệt. Bạn sẽ nhận thông báo khi có kết quả; trong lúc chờ chưa nộp được hồ sơ
                mới.
              </p>
            )}
            {application.status === 'APPROVED' && (
              <p className="text-sm text-muted-foreground">
                Hồ sơ đã được duyệt. Hãy đăng nhập lại nếu chưa thấy trang quản lý sân.
              </p>
            )}
            {application.status === 'REJECTED' && (
              <Button onClick={() => setApplying(true)}>Nộp hồ sơ mới</Button>
            )}
          </CardContent>
        </Card>
      )}

      {canApply && (!application || applying) && (
        <OwnerApplicationForm
          user={user}
          onSubmitted={(created) => {
            queryClient.setQueryData(ownerApplicationQueries.mine().queryKey, created)
            setApplying(false)
          }}
        />
      )}
    </div>
  )
}
