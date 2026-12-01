import { delay, http, HttpResponse } from 'msw'
import type { Announcement } from '@/entities/offer'
import type { Review } from '@/entities/review'
import { db, type MockAnnouncement } from '../db'
import { findCourt, findUser, findVenue, toVenueDetail, toVenueSummary } from '../logic'
import { DAY, iso } from '../time'
import { api, guarded, notFound, paginate, param } from '../utils'

export function toAnnouncement(item: MockAnnouncement): Announcement {
  return {
    id: item.id,
    venueId: item.venueId,
    venueName: findVenue(item.venueId)?.name ?? '',
    title: item.title,
    content: item.content,
    imageUrls: item.imageUrls,
    status: item.status,
    rejectionReason: item.rejectionReason,
    createdAt: item.createdAt,
    approvedAt: item.approvedAt,
    visibleUntil: item.approvedAt ? iso(new Date(item.approvedAt).getTime() + 90 * DAY) : null,
  }
}

export const venueHandlers = [
  http.get(
    api('/sports'),
    guarded(null, ({ request }) => HttpResponse.json(paginate(db.sports, new URL(request.url), 100))),
  ),

  http.get(
    api('/venues'),
    guarded(null, async ({ request }) => {
      await delay(400)
      const url = new URL(request.url)
      const get = (key: string) => url.searchParams.get(key) ?? undefined
      const q = get('q')?.toLowerCase()
      const num = (key: string) => (get(key) !== undefined ? Number(get(key)) : undefined)
      const lat = num('lat')
      const lng = num('lng')
      const minPrice = num('minPrice')
      const maxPrice = num('maxPrice')
      const minRating = num('minRating')

      let items = db.venues
        .map((venue) => toVenueSummary(venue, lat, lng))
        .filter(
          (venue) =>
            (!q || `${venue.name} ${venue.address}`.toLowerCase().includes(q)) &&
            (!get('sportId') || venue.sports.some((sport) => sport.id === get('sportId'))) &&
            (!get('district') || venue.district === get('district')) &&
            (minPrice === undefined || venue.minPricePerHour >= minPrice) &&
            (maxPrice === undefined || venue.minPricePerHour <= maxPrice) &&
            (minRating === undefined || (venue.ratingAverage ?? 0) >= minRating) &&
            (get('featured') !== 'true' || venue.featured),
        )

      const sort = get('sort') ?? 'ratingAverage,desc'
      items = [...items].sort((a, b) => {
        if (sort === 'minPricePerHour,asc') return a.minPricePerHour - b.minPricePerHour
        if (sort === 'minPricePerHour,desc') return b.minPricePerHour - a.minPricePerHour
        if (sort === 'distance,asc') return (a.distanceKm ?? Infinity) - (b.distanceKm ?? Infinity)
        return (b.ratingAverage ?? 0) - (a.ratingAverage ?? 0)
      })
      return HttpResponse.json(paginate(items, url))
    }),
  ),

  http.get(
    api('/venues/:venueId'),
    guarded(null, async ({ params }) => {
      await delay(300)
      const venue = findVenue(param(params, 'venueId'))
      return venue ? HttpResponse.json(toVenueDetail(venue)) : notFound()
    }),
  ),

  http.get(
    api('/venues/:venueId/reviews'),
    guarded(null, ({ params, request }) => {
      const venueId = param(params, 'venueId')
      const items: Review[] = db.reviews
        .filter((review) => review.venueId === venueId)
        .sort((a, b) => b.createdAt.localeCompare(a.createdAt))
        .map((review) => {
          const booking = db.bookings.find((item) => item.id === review.bookingId)
          return {
            id: review.id,
            bookingId: review.bookingId,
            venueId: review.venueId,
            authorName: findUser(review.authorId)?.fullName ?? 'Thành viên',
            courtName: booking ? (findCourt(booking.courtId)?.name ?? '') : 'Sân 1',
            rating: review.rating,
            content: review.content,
            imageUrls: review.imageUrls,
            createdAt: review.createdAt,
            updatedAt: review.updatedAt,
            editableUntil: iso(new Date(review.createdAt).getTime() + 7 * DAY),
          }
        })
      return HttpResponse.json(paginate(items, new URL(request.url), 5))
    }),
  ),

  http.get(
    api('/announcements'),
    guarded(null, ({ request }) => {
      const url = new URL(request.url)
      const venueId = url.searchParams.get('venueId')
      const nowMs = Date.now()
      const items = db.announcements
        .filter(
          (item) =>
            item.status === 'APPROVED' &&
            item.approvedAt &&
            new Date(item.approvedAt).getTime() + 90 * DAY > nowMs &&
            (!venueId || item.venueId === venueId),
        )
        .sort((a, b) => (b.approvedAt ?? '').localeCompare(a.approvedAt ?? ''))
        .map(toAnnouncement)
      return HttpResponse.json(paginate(items, url, 12))
    }),
  ),
]
