import { useQuery } from '@tanstack/react-query'
import { Megaphone } from 'lucide-react'
import { useState } from 'react'
import { AnnouncementCard, offerQueries } from '@/entities/offer'
import { EmptyState, ErrorState, PageHeader, Pagination, Skeleton } from '@/shared/ui'

/** Trang "Nổi bật" (UC-19): thông báo, khuyến mãi của các sân đã được duyệt, còn hạn 3 tháng. */
export function FeaturedPage() {
  const [page, setPage] = useState(0)
  const { data, isPending, isError, refetch } = useQuery(offerQueries.publicAnnouncements({ page }))

  return (
    <div className="container-page space-y-8 py-8 sm:py-10">
      <PageHeader title="Nổi bật" description="Khuyến mãi, giải đấu và lịch bảo trì từ các sân." />
      {isError ? (
        <ErrorState onRetry={() => void refetch()} />
      ) : isPending ? (
        <div className="grid gap-6 sm:grid-cols-2 lg:grid-cols-3">
          {Array.from({ length: 3 }, (_, index) => (
            <Skeleton key={index} className="h-64" />
          ))}
        </div>
      ) : data.items.length === 0 ? (
        <EmptyState icon={Megaphone} title="Chưa có thông báo nào" description="Quay lại sau nhé." />
      ) : (
        <>
          <div className="grid gap-6 sm:grid-cols-2 lg:grid-cols-3">
            {data.items.map((item) => (
              <AnnouncementCard key={item.id} announcement={item} />
            ))}
          </div>
          <Pagination page={data.page} totalPages={data.totalPages} onChange={setPage} />
        </>
      )}
    </div>
  )
}
