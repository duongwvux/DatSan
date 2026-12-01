import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { List, Map as MapIcon, SearchX, SlidersHorizontal } from 'lucide-react'
import { lazy, Suspense } from 'react'
import { useSearchParams } from 'react-router'
import { VenueCard, VenueCardSkeleton, venueQueries, type VenueSearchParams } from '@/entities/venue'
import { VenueFilters, activeFilterCount, parseVenueSearch, toSearchString } from '@/features/search-venues'
import {
  Button,
  EmptyState,
  ErrorState,
  PageHeader,
  Pagination,
  Sheet,
  SheetContent,
  SheetHeader,
  SheetTitle,
  SheetTrigger,
  Skeleton,
} from '@/shared/ui'

const VenueMap = lazy(() => import('@/widgets/venue-map'))

/** UC-01 — tìm sân: bộ lọc Q21 đồng bộ URL, sắp xếp, phân trang, chế độ xem bản đồ. */
export function VenuesPage() {
  const [searchParams, setSearchParams] = useSearchParams()
  const params = parseVenueSearch(searchParams)
  const view = searchParams.get('view') === 'map' ? 'map' : 'list'
  const { data, isPending, isError, refetch, isPlaceholderData } = useQuery({
    ...venueQueries.search(view === 'map' ? { ...params, page: 0, size: 100 } : params),
    placeholderData: keepPreviousData,
  })

  const update = (next: VenueSearchParams, nextView = view) => {
    const search = new URLSearchParams(toSearchString(next))
    if (nextView === 'map') search.set('view', 'map')
    setSearchParams(search)
  }

  const filters = <VenueFilters value={params} onChange={(next) => update(next)} />
  const count = activeFilterCount(params)

  return (
    <div className="container-page space-y-6 py-8 sm:py-10">
      <PageHeader
        title="Tìm sân"
        description={data ? `${data.totalElements} sân phù hợp` : 'Đang tìm sân phù hợp…'}
        actions={
          <div className="flex gap-2">
            <Sheet>
              <SheetTrigger asChild>
                <Button variant="outline" className="lg:hidden">
                  <SlidersHorizontal />
                  Bộ lọc{count > 0 && ` (${count})`}
                </Button>
              </SheetTrigger>
              <SheetContent side="left" className="w-[min(22rem,90vw)] overflow-y-auto">
                <SheetHeader>
                  <SheetTitle>Bộ lọc</SheetTitle>
                </SheetHeader>
                <div className="px-4 pb-6">{filters}</div>
              </SheetContent>
            </Sheet>
            <div className="inline-flex rounded-md border p-0.5" role="group" aria-label="Kiểu hiển thị">
              <Button
                size="sm"
                variant={view === 'list' ? 'default' : 'ghost'}
                aria-pressed={view === 'list'}
                onClick={() => update(params, 'list')}
              >
                <List />
                Danh sách
              </Button>
              <Button
                size="sm"
                variant={view === 'map' ? 'default' : 'ghost'}
                aria-pressed={view === 'map'}
                onClick={() => update(params, 'map')}
              >
                <MapIcon />
                Bản đồ
              </Button>
            </div>
          </div>
        }
      />

      <div className="grid gap-8 lg:grid-cols-[17rem_1fr]">
        <aside className="hidden lg:block">{filters}</aside>

        <div className="min-w-0 space-y-6" aria-busy={isPending || isPlaceholderData}>
          {isError ? (
            <ErrorState title="Không tải được kết quả" onRetry={() => void refetch()} />
          ) : !isPending && data.items.length === 0 ? (
            <EmptyState
              icon={SearchX}
              title="Không tìm thấy sân"
              description="Thử bỏ bớt bộ lọc, đổi khu vực hoặc khoảng giá."
              action={
                <Button variant="outline" onClick={() => update({ page: 0 })}>
                  Xóa bộ lọc
                </Button>
              }
            />
          ) : view === 'map' ? (
            <Suspense fallback={<Skeleton className="h-[70vh] w-full" />}>
              {data ? (
                <VenueMap venues={data.items} className="h-[70vh]" />
              ) : (
                <Skeleton className="h-[70vh] w-full" />
              )}
            </Suspense>
          ) : (
            <>
              <div className="grid gap-6 sm:grid-cols-2 xl:grid-cols-3">
                {isPending
                  ? Array.from({ length: 6 }, (_, index) => <VenueCardSkeleton key={index} />)
                  : data.items.map((venue) => <VenueCard key={venue.id} venue={venue} />)}
              </div>
              {data && (
                <Pagination
                  page={data.page}
                  totalPages={data.totalPages}
                  onChange={(page) => {
                    update({ ...params, page })
                    window.scrollTo({ top: 0, behavior: 'smooth' })
                  }}
                />
              )}
            </>
          )}
        </div>
      </div>
    </div>
  )
}
