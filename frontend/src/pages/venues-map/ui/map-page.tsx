import { useQuery } from '@tanstack/react-query'
import { lazy, Suspense, useState } from 'react'
import { sportQueries } from '@/entities/sport'
import { venueQueries } from '@/entities/venue'
import { cn } from '@/shared/lib'
import { ErrorState, PageHeader, Skeleton } from '@/shared/ui'

const VenueMap = lazy(() => import('@/widgets/venue-map'))

/** Trang bản đồ (mo-ta-du-an.md): đánh dấu toàn bộ sân trong hệ thống; lọc nhanh theo môn. */
export function MapPage() {
  const [sportId, setSportId] = useState<string | undefined>()
  const { data: sports } = useQuery(sportQueries.list())
  const { data, isPending, isError, refetch } = useQuery(venueQueries.search({ sportId, size: 100 }))

  return (
    <div className="container-page space-y-6 py-8 sm:py-10">
      <PageHeader
        title="Bản đồ sân"
        description={
          data
            ? `${data.totalElements} sân trên bản đồ. Bấm vào điểm đánh dấu để xem tóm tắt và chỉ đường.`
            : 'Đang tải…'
        }
      />
      <div className="flex flex-wrap gap-2" role="group" aria-label="Lọc theo môn">
        {[{ id: undefined, name: 'Tất cả' }, ...(sports ?? [])].map((sport) => (
          <button
            key={sport.id ?? 'all'}
            type="button"
            aria-pressed={sportId === sport.id}
            onClick={() => setSportId(sport.id)}
            className={cn(
              'rounded-full border px-3 py-1.5 text-sm transition-colors',
              sportId === sport.id ? 'border-foreground bg-foreground text-background' : 'hover:bg-accent',
            )}
          >
            {sport.name}
          </button>
        ))}
      </div>
      {isError ? (
        <ErrorState onRetry={() => void refetch()} />
      ) : (
        <Suspense fallback={<Skeleton className="h-[70vh] w-full" />}>
          {isPending ? (
            <Skeleton className="h-[70vh] w-full" />
          ) : (
            <VenueMap venues={data.items} className="h-[70vh]" />
          )}
        </Suspense>
      )}
    </div>
  )
}
