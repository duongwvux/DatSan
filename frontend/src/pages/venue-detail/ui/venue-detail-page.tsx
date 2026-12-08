import { useQuery } from '@tanstack/react-query'
import { Check, MapPin, Navigation, Phone, Star } from 'lucide-react'
import { lazy, Suspense, useState, type ReactNode } from 'react'
import { Link, useParams } from 'react-router'
import { AnnouncementCard, offerQueries } from '@/entities/offer'
import { ReviewItem, reviewQueries } from '@/entities/review'
import { DAY_OF_WEEK_LABEL, venueQueries, type VenueDetail } from '@/entities/venue'
import { isApiError } from '@/shared/api'
import { routes } from '@/shared/config'
import { formatVnd } from '@/shared/lib'
import { Badge, Button, EmptyState, ErrorState, Pagination, Skeleton } from '@/shared/ui'
import { BookingSection } from './booking-section'

const LocationMap = lazy(() => import('./location-map'))

function Section({ id, title, children }: { id?: string; title: string; children: ReactNode }) {
  return (
    <section id={id} aria-labelledby={`${id ?? title}-title`} className="space-y-4">
      <h2 id={`${id ?? title}-title`} className="text-xl font-semibold">
        {title}
      </h2>
      {children}
    </section>
  )
}

/** Giờ mở cửa của địa điểm theo thứ: sớm nhất và muộn nhất trong các sân con. */
function openingTable(venue: VenueDetail) {
  return [1, 2, 3, 4, 5, 6, 7].map((day) => {
    const hours = venue.courts
      .map((court) => court.openingHours.find((item) => item.dayOfWeek === day))
      .filter((item) => item && !item.closed)
    if (hours.length === 0) return { day, text: 'Nghỉ' }
    const open = hours.map((item) => item!.openTime).sort()[0]
    const close = hours
      .map((item) => item!.closeTime)
      .sort()
      .at(-1)
    return { day, text: `${open} – ${close}` }
  })
}

/** UC-01 — chi tiết cụm sân. */
export function VenueDetailPage() {
  const { venueId = '' } = useParams()
  const { data: venue, isPending, isError, error, refetch } = useQuery(venueQueries.detail(venueId))
  const [reviewPage, setReviewPage] = useState(0)
  const reviews = useQuery({ ...reviewQueries.byVenue(venueId, reviewPage), enabled: !!venue })
  const announcements = useQuery({ ...offerQueries.publicAnnouncements({ venueId }), enabled: !!venue })

  if (isPending) {
    return (
      <div className="container-page space-y-6 py-10">
        <Skeleton className="h-10 w-2/3" />
        <Skeleton className="aspect-[21/9] w-full" />
        <Skeleton className="h-40 w-full" />
      </div>
    )
  }
  if (isError) {
    return (
      <div className="container-page py-10">
        {isApiError(error, 'RESOURCE_NOT_FOUND') ? (
          <EmptyState
            title="Không tìm thấy sân"
            description="Sân có thể đã ngừng hoạt động."
            action={
              <Button asChild>
                <Link to={routes.venues}>Tìm sân khác</Link>
              </Button>
            }
          />
        ) : (
          <ErrorState onRetry={() => void refetch()} />
        )}
      </div>
    )
  }

  const [cover, ...gallery] = venue.imageUrls

  return (
    <div className="container-page space-y-10 py-8 sm:py-10">
      <header className="space-y-3">
        <div className="flex flex-wrap gap-1.5">
          {venue.sports.map((sport) => (
            <Badge key={sport.id} variant="secondary">
              {sport.name}
            </Badge>
          ))}
        </div>
        <h1 className="text-3xl font-semibold tracking-[-0.03em] sm:text-4xl">{venue.name}</h1>
        <div className="flex flex-wrap items-center gap-x-5 gap-y-2 text-sm text-muted-foreground">
          <span className="flex items-center gap-1">
            <MapPin className="size-4" /> {venue.address}
          </span>
          {venue.ratingAverage !== null && (
            <a href="#reviews" className="flex items-center gap-1 text-foreground">
              <Star className="size-4 fill-current" />
              {venue.ratingAverage.toFixed(1)}{' '}
              <span className="text-muted-foreground">({venue.ratingCount} đánh giá)</span>
            </a>
          )}
          {venue.minPricePerHour > 0 && <span>Từ {formatVnd(venue.minPricePerHour)}/giờ</span>}
        </div>
      </header>

      {cover ? (
        <div className="grid gap-2 sm:grid-cols-[2fr_1fr]">
          <img src={cover} alt={venue.name} className="aspect-[16/9] w-full rounded-md object-cover" />
          {gallery.length > 0 && (
            <div className="grid gap-2">
              {gallery.slice(0, 2).map((url) => (
                <img
                  key={url}
                  src={url}
                  alt=""
                  loading="lazy"
                  className="aspect-[16/9] w-full rounded-md object-cover"
                />
              ))}
            </div>
          )}
        </div>
      ) : (
        <div className="grid aspect-[21/9] place-items-center rounded-md bg-muted text-muted-foreground">
          Chưa có ảnh
        </div>
      )}

      <div className="grid gap-10 lg:grid-cols-[1fr_20rem]">
        <div className="min-w-0 space-y-10">
          {announcements.data && announcements.data.items.length > 0 && (
            <Section title="Ưu đãi và thông báo">
              <div className="grid gap-4 sm:grid-cols-2">
                {announcements.data.items.map((item) => (
                  <AnnouncementCard key={item.id} announcement={item} showVenue={false} />
                ))}
              </div>
            </Section>
          )}

          <Section id="booking" title="Đặt sân">
            <BookingSection venue={venue} />
          </Section>

          <Section title="Giới thiệu">
            <p className="leading-relaxed whitespace-pre-line">{venue.description}</p>
            {venue.amenities.length > 0 && (
              <ul className="grid gap-2 sm:grid-cols-2">
                {venue.amenities.map((amenity) => (
                  <li key={amenity} className="flex items-center gap-2 text-sm">
                    <Check className="size-4 text-court-green" /> {amenity}
                  </li>
                ))}
              </ul>
            )}
          </Section>

          <Section title="Bảng giá">
            {venue.priceTable.length === 0 ? (
              <p className="text-sm text-muted-foreground">Chủ sân chưa công bố bảng giá.</p>
            ) : (
              <div className="overflow-x-auto rounded-md border">
                <table className="w-full text-sm">
                  <thead className="bg-muted/50 text-left">
                    <tr>
                      <th className="px-3 py-2 font-medium">Áp dụng</th>
                      <th className="px-3 py-2 font-medium">Khung giờ</th>
                      <th className="px-3 py-2 text-right font-medium">Giá / giờ</th>
                    </tr>
                  </thead>
                  <tbody>
                    {venue.priceTable.map((row, index) => (
                      <tr key={index} className="border-t">
                        <td className="px-3 py-2">{row.label}</td>
                        <td className="px-3 py-2 tabular">
                          {row.startTime} – {row.endTime}
                        </td>
                        <td className="px-3 py-2 text-right font-medium tabular">
                          {formatVnd(row.pricePerHour)}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
            <p className="text-xs text-muted-foreground">
              Giá ngày lễ được ưu tiên hơn giá theo thứ, giá theo thứ ưu tiên hơn giá mặc định. Tổng tiền
              chính xác hiện khi bạn chọn giờ.
            </p>
          </Section>

          <Section id="reviews" title={`Đánh giá (${venue.ratingCount})`}>
            {reviews.isPending ? (
              <Skeleton className="h-32 w-full" />
            ) : reviews.isError ? (
              <ErrorState onRetry={() => void reviews.refetch()} />
            ) : reviews.data.items.length === 0 ? (
              <p className="text-sm text-muted-foreground">Chưa có đánh giá từ thành viên đã chơi.</p>
            ) : (
              <>
                <div>
                  {reviews.data.items.map((review) => (
                    <ReviewItem key={review.id} review={review} />
                  ))}
                </div>
                <Pagination
                  page={reviews.data.page}
                  totalPages={reviews.data.totalPages}
                  onChange={setReviewPage}
                />
              </>
            )}
          </Section>
        </div>

        <aside className="space-y-6">
          <div className="space-y-3 rounded-md border bg-card p-4">
            <p className="font-semibold">Giờ mở cửa</p>
            <dl className="grid grid-cols-2 gap-y-1 text-sm">
              {openingTable(venue).map((row) => (
                <div key={row.day} className="contents">
                  <dt className="text-muted-foreground">{DAY_OF_WEEK_LABEL[row.day]}</dt>
                  <dd className="text-right tabular">{row.text}</dd>
                </div>
              ))}
            </dl>
          </div>

          <div className="space-y-3 rounded-md border bg-card p-4">
            <p className="font-semibold">Sân con</p>
            <ul className="space-y-1 text-sm">
              {venue.courts.map((court) => (
                <li key={court.id} className="flex justify-between gap-2">
                  <span>{court.name}</span>
                  <span className="text-muted-foreground">{court.sportName}</span>
                </li>
              ))}
            </ul>
          </div>

          <div className="space-y-2 rounded-md border bg-card p-4 text-sm">
            <p className="font-semibold">Chủ sân</p>
            <p>{venue.owner.fullName}</p>
            {venue.owner.phone && (
              <a
                href={`tel:${venue.owner.phone}`}
                className="flex items-center gap-2 underline-offset-4 hover:underline"
              >
                <Phone className="size-4" /> {venue.owner.phone}
              </a>
            )}
          </div>

          {venue.location && (
            <div className="space-y-2">
              <Suspense fallback={<Skeleton className="h-60 w-full" />}>
                <LocationMap venue={venue} />
              </Suspense>
              <Button asChild variant="outline" className="w-full">
                <a
                  href={`https://www.google.com/maps/dir/?api=1&destination=${venue.location.lat},${venue.location.lng}`}
                  target="_blank"
                  rel="noreferrer"
                >
                  <Navigation /> Chỉ đường
                </a>
              </Button>
            </div>
          )}
        </aside>
      </div>
    </div>
  )
}
