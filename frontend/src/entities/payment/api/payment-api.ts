import { queryOptions } from '@tanstack/react-query'
import { http } from '@/shared/api'
import type { PaymentRequest } from '../model/types'

export const paymentApi = {
  /** Mỗi lần gọi là một lần thanh toán mới, kèm link VNPAY riêng. Ở PAYMENT_GRACE trả 409 PAYMENT_GRACE_NO_NEW_REQUEST. */
  create: (bookingId: string) =>
    http.post<PaymentRequest>(`/bookings/${bookingId}/payment-requests`).then((res) => res.data),
  /** Lần thanh toán gần nhất; 404 khi đơn chưa bấm thanh toán lần nào. */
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
