import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { Loader2 } from 'lucide-react'
import { useRef } from 'react'
import { useForm } from 'react-hook-form'
import { toast } from 'sonner'
import { z } from 'zod'
import { bookingQueries, ownerBookingApi } from '@/entities/booking'
import { courtQueries } from '@/entities/court'
import { dateOfBirthSchema, fullNameSchema, phoneSchema } from '@/entities/session'
import { ApiError, errorMessage } from '@/shared/api'
import { formatDate, formatTime, newIdempotencyKey } from '@/shared/lib'
import { Button, FormAlert, FormField, Input, Textarea } from '@/shared/ui'

const schema = z.object({
  fullName: fullNameSchema,
  dateOfBirth: dateOfBirthSchema,
  phone: phoneSchema,
  discountCode: z.string().trim().max(50),
  actualReceived: z.string().regex(/^\d*$/, 'Chỉ nhập số'),
  note: z.string().max(500),
})
type Values = z.input<typeof schema>

/**
 * UC-13 (B-07) — chủ sân đặt hộ khách vãng lai: bắt buộc họ tên, ngày sinh, SĐT của khách;
 * tạo thẳng CONFIRMED, không qua thanh toán (POST /owner/guest-bookings + Idempotency-Key).
 */
export function GuestBookingForm({
  selection,
  onDone,
}: {
  selection: { courtId: string; courtName: string; startAt: string; endAt: string }
  onDone: () => void
}) {
  const queryClient = useQueryClient()
  const idempotencyKey = useRef(newIdempotencyKey())
  const form = useForm<Values>({
    resolver: zodResolver(schema),
    defaultValues: {
      fullName: '',
      dateOfBirth: '',
      phone: '',
      discountCode: '',
      actualReceived: '0',
      note: '',
    },
  })
  const { errors } = form.formState

  const create = useMutation({
    mutationFn: (values: Values) =>
      ownerBookingApi.createGuest(
        {
          courtId: selection.courtId,
          startAt: selection.startAt,
          endAt: selection.endAt,
          discountCode: values.discountCode.trim().toUpperCase() || null,
          guest: {
            fullName: values.fullName.trim(),
            dateOfBirth: values.dateOfBirth,
            phone: values.phone.trim(),
          },
          actualReceived: Number(values.actualReceived || 0),
          note: values.note.trim() || undefined,
        },
        idempotencyKey.current,
      ),
    onSuccess: (booking) => {
      toast.success(`Đã đặt hộ khách, mã đơn ${booking.bookingCode}.`)
      void queryClient.invalidateQueries({ queryKey: bookingQueries.ownerAll() })
      void queryClient.invalidateQueries({ queryKey: courtQueries.availabilityAll() })
      onDone()
    },
    onError: (error) => {
      idempotencyKey.current = newIdempotencyKey()
      if (error instanceof ApiError && error.is('DISCOUNT_CODE_INVALID'))
        return form.setError('discountCode', { message: 'Mã giảm giá không hợp lệ cho sân này.' })
      if (error instanceof ApiError && error.is('BOOKING_SLOT_TAKEN'))
        return form.setError('root', { message: 'Khung giờ vừa có người đặt. Hãy chọn khung khác.' })
      form.setError('root', {
        message:
          error instanceof ApiError && error.fieldErrors[0]
            ? error.fieldErrors[0].message
            : errorMessage(error),
      })
      void queryClient.invalidateQueries({ queryKey: courtQueries.availabilityAll() })
    },
  })

  return (
    <form onSubmit={form.handleSubmit((values) => create.mutate(values))} className="space-y-4" noValidate>
      <p className="rounded-md bg-muted px-3 py-2 text-sm">
        {selection.courtName} · {formatTime(selection.startAt)}–{formatTime(selection.endAt)},{' '}
        {formatDate(selection.startAt)}
      </p>
      <FormField label="Họ tên khách" htmlFor="guest-name" error={errors.fullName?.message} required>
        <Input id="guest-name" {...form.register('fullName')} />
      </FormField>
      <div className="grid gap-4 sm:grid-cols-2">
        <FormField label="Ngày sinh" htmlFor="guest-dob" error={errors.dateOfBirth?.message} required>
          <Input id="guest-dob" type="date" {...form.register('dateOfBirth')} />
        </FormField>
        <FormField label="Số điện thoại" htmlFor="guest-phone" error={errors.phone?.message} required>
          <Input id="guest-phone" type="tel" {...form.register('phone')} />
        </FormField>
        <FormField label="Mã giảm giá" htmlFor="guest-code" error={errors.discountCode?.message}>
          <Input id="guest-code" className="uppercase" {...form.register('discountCode')} />
        </FormField>
        <FormField
          label="Tiền đã thu (đồng)"
          htmlFor="guest-received"
          error={errors.actualReceived?.message}
          hint="Để 0 nếu chưa thu, cập nhật sau được."
        >
          <Input id="guest-received" inputMode="numeric" {...form.register('actualReceived')} />
        </FormField>
      </div>
      <FormField label="Ghi chú" htmlFor="guest-note">
        <Textarea id="guest-note" rows={2} {...form.register('note')} />
      </FormField>
      {errors.root && <FormAlert>{errors.root.message}</FormAlert>}
      <Button type="submit" disabled={create.isPending}>
        {create.isPending && <Loader2 className="animate-spin" />}
        Tạo đơn đặt hộ
      </Button>
    </form>
  )
}
