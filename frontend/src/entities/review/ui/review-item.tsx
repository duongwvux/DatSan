import { formatDate } from '@/shared/lib'
import { StarRating } from '@/shared/ui'
import type { Review } from '../model/types'

export function ReviewItem({ review }: { review: Review }) {
  return (
    <article className="space-y-2 border-b py-4 last:border-b-0">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <p className="font-medium">{review.authorName}</p>
        <span className="text-sm text-muted-foreground">
          {review.courtName} · {formatDate(review.createdAt)}
          {review.updatedAt && ' · đã sửa'}
        </span>
      </div>
      <StarRating value={review.rating} size="sm" />
      {review.content && <p className="text-sm leading-relaxed whitespace-pre-line">{review.content}</p>}
      {review.imageUrls.length > 0 && (
        <div className="flex gap-2 overflow-x-auto">
          {review.imageUrls.map((url) => (
            <img
              key={url}
              src={url}
              alt=""
              loading="lazy"
              className="size-20 shrink-0 rounded-md object-cover"
            />
          ))}
        </div>
      )}
    </article>
  )
}
