import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { Loader2 } from 'lucide-react'
import { useState } from 'react'
import { Controller, useForm } from 'react-hook-form'
import { toast } from 'sonner'
import { bookingQueries, canEditReview, type Booking } from '@/entities/booking'
import { reviewApi } from '@/entities/review'
import { ApiError, errorMessage, type UploadedFile } from '@/shared/api'
import { formatDateTime } from '@/shared/lib'
import { Button, FileUpload, FormAlert, FormField, StarRating, Textarea } from '@/shared/ui'
import { reviewSchema, type ReviewValues } from '../model/review-schema'

/**
 * UC-08: viết đánh giá cho đơn COMPLETED (POST /bookings/{id}/reviews); sửa trong 7 ngày (PATCH /reviews/{id}),
 * quá hạn thì ẩn nút sửa (Q12).
 */
export function ReviewSection({ booking }: { booking: Booking }) {
  const [editing, setEditing] = useState(false)
  const review = booking.review

  if (booking.status !== 'COMPLETED') return null

  if (review && !editing) {
    return (
      <div className="space-y-2">
        <StarRating value={review.rating} />
        {review.content && <p className="text-sm whitespace-pre-line">{review.content}</p>}
        {canEditReview(review) ? (
          <div className="flex flex-wrap items-center gap-3">
            <Button variant="outline" size="sm" onClick={() => setEditing(true)}>
              Sửa đánh giá
            </Button>
            <span className="text-xs text-muted-foreground">
              Sửa được đến {formatDateTime(review.editableUntil)}
            </span>
          </div>
        ) : (
          <p className="text-xs text-muted-foreground">Đã quá 7 ngày nên không sửa được đánh giá.</p>
        )}
      </div>
    )
  }

  return <ReviewForm booking={booking} onDone={() => setEditing(false)} />
}

function ReviewForm({ booking, onDone }: { booking: Booking; onDone: () => void }) {
  const queryClient = useQueryClient()
  const existing = booking.review
  const [images, setImages] = useState<UploadedFile[]>([])
  const form = useForm<ReviewValues>({
    resolver: zodResolver(reviewSchema),
    defaultValues: { rating: existing?.rating ?? 0, content: existing?.content ?? '' },
  })
  const { errors } = form.formState

  const save = useMutation({
    mutationFn: (values: ReviewValues) => {
      const body = {
        rating: values.rating,
        content: values.content.trim(),
        imageUploadIds: images.map((img) => img.id),
      }
      return existing ? reviewApi.update(existing.id, body) : reviewApi.create(booking.id, body)
    },
    onSuccess: () => {
      toast.success(existing ? 'Đã cập nhật đánh giá.' : 'Cảm ơn bạn đã đánh giá!')
      void queryClient.invalidateQueries({ queryKey: bookingQueries.detail(booking.id).queryKey })
      void queryClient.invalidateQueries({ queryKey: ['reviews', 'venue', booking.place.venueId] })
      onDone()
    },
    onError: (error) => {
      const message =
        error instanceof ApiError && error.is('REVIEW_EDIT_WINDOW_CLOSED')
          ? 'Đã quá 7 ngày kể từ lúc đánh giá nên không sửa được nữa.'
          : error instanceof ApiError && error.is('REVIEW_ALREADY_EXISTS')
            ? 'Bạn đã đánh giá đơn này rồi.'
            : errorMessage(error)
      form.setError('root', { message })
      void queryClient.invalidateQueries({ queryKey: bookingQueries.detail(booking.id).queryKey })
    },
  })

  return (
    <form onSubmit={form.handleSubmit((values) => save.mutate(values))} className="space-y-4" noValidate>
      <FormField label="Bạn chấm sân mấy sao?" error={errors.rating?.message} required>
        <Controller
          control={form.control}
          name="rating"
          render={({ field }) => <StarRating value={field.value} onChange={field.onChange} size="lg" />}
        />
      </FormField>
      <FormField label="Nhận xét" htmlFor="review-content" error={errors.content?.message}>
        <Textarea
          id="review-content"
          rows={4}
          maxLength={2000}
          placeholder="Mặt sân, ánh sáng, thái độ phục vụ…"
          {...form.register('content')}
        />
      </FormField>
      <FormField label="Ảnh (tối đa 5)">
        <FileUpload
          purpose="REVIEW_IMAGE"
          kind="image"
          value={images}
          onChange={setImages}
          maxFiles={5}
          label="Thêm ảnh"
        />
      </FormField>
      {errors.root && <FormAlert>{errors.root.message}</FormAlert>}
      <div className="flex gap-2">
        <Button type="submit" disabled={save.isPending}>
          {save.isPending && <Loader2 className="animate-spin" />}
          {existing ? 'Lưu đánh giá' : 'Gửi đánh giá'}
        </Button>
        {existing && (
          <Button type="button" variant="ghost" onClick={onDone}>
            Thôi
          </Button>
        )}
      </div>
    </form>
  )
}
