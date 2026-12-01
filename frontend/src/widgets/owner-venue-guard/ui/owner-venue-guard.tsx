import { useQuery } from '@tanstack/react-query'
import { MapPinPlus } from 'lucide-react'
import type { ReactNode } from 'react'
import { Link } from 'react-router'
import { venueQueries, type OwnerVenue } from '@/entities/venue'
import { isApiError } from '@/shared/api'
import { routes } from '@/shared/config'
import { Button, EmptyState, ErrorState, Skeleton } from '@/shared/ui'

/**
 * Khu vực chủ sân khi chưa có địa điểm (GET /owner/venue trả 404): hướng dẫn tạo địa điểm trước.
 * Q02: địa điểm được tạo khi hồ sơ chủ sân được duyệt; mỗi chủ sân tối đa 1 địa điểm.
 */
export function OwnerVenueGuard({ children }: { children: (venue: OwnerVenue) => ReactNode }) {
  const { data, isPending, isError, error, refetch } = useQuery({ ...venueQueries.owner(), retry: false })

  if (isPending) return <Skeleton className="h-64 w-full" />
  if (isError) {
    if (isApiError(error, 'RESOURCE_NOT_FOUND')) {
      return (
        <EmptyState
          icon={MapPinPlus}
          title="Bạn chưa có địa điểm"
          description="Địa điểm được tạo từ hồ sơ chủ sân khi quản trị viên duyệt. Hãy kiểm tra hoặc nộp hồ sơ chủ sân, sau đó quay lại để thêm sân con, giờ mở cửa và bảng giá."
          action={
            <Button asChild>
              <Link to={routes.ownerApplication}>Xem hồ sơ chủ sân</Link>
            </Button>
          }
        />
      )
    }
    return <ErrorState onRetry={() => void refetch()} />
  }
  return <>{children(data)}</>
}
