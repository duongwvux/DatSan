import { queryOptions } from '@tanstack/react-query'
import { http } from '@/shared/api'
import type { PaymentRequest } from '../model/types'

export const paymentApi = {
  /** Gọi lại nhận đúng yêu cầu cũ; ở PAYMENT_GRACE trả 409 PAYMENT_GRACE_NO_NEW_REQUEST. */
  create: (bookingId: string) =>
    http.post<PaymentRequest>(`/bookings/${bookingId}/payment-requests`).then((res) => res.data),
  current: (bookingId: string) =>
    http.get<PaymentRequest>(`/bookings/${bookingId}/payment-requests/current`).then((res) => res.data),
}

export const paymentQueries = {
  current: (bookingId: string) =>
    queryOptions({
      queryKey: ['payments', bookingId, 'current'] as const,
      queryFn: () => paymentApi.current(bookingId),
    }),
}
