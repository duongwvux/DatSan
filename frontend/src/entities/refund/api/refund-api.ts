import { queryOptions } from '@tanstack/react-query'
import { http, type PageResponse } from '@/shared/api'
import type {
  CompleteRefundRequest,
  Refund,
  RefundListItem,
  RefundResolutionRequest,
  RefundStatus,
} from '../model/types'

export const refundApi = {
  /** Thành viên xác nhận đã nhận tiền (T20). */
  memberConfirm: (refundId: string) =>
    http.post<Refund>(`/refunds/${refundId}/member-confirmations`).then((res) => res.data),

  ownerList: (params: { status?: RefundStatus; page?: number; size?: number }) =>
    http.get<PageResponse<RefundListItem>>('/owner/refunds', { params }).then((res) => res.data),

  /** Bắt buộc Idempotency-Key (mục 5.2). */
  ownerComplete: (refundId: string, body: CompleteRefundRequest, idempotencyKey: string) =>
    http
      .post<RefundListItem>(`/owner/refunds/${refundId}/completions`, body, {
        headers: { 'Idempotency-Key': idempotencyKey },
      })
      .then((res) => res.data),

  adminList: (params: { escalated?: boolean; page?: number; size?: number }) =>
    http.get<PageResponse<RefundListItem>>('/admin/refunds', { params }).then((res) => res.data),

  adminResolve: (refundId: string, body: RefundResolutionRequest) =>
    http.post<RefundListItem>(`/admin/refunds/${refundId}/resolutions`, body).then((res) => res.data),
}

export const refundQueries = {
  ownerAll: () => ['owner', 'refunds'] as const,
  ownerList: (params: { status?: RefundStatus; page?: number }) =>
    queryOptions({
      queryKey: [...refundQueries.ownerAll(), params] as const,
      queryFn: () => refundApi.ownerList(params),
    }),
  adminAll: () => ['admin', 'refunds'] as const,
  adminList: (params: { escalated?: boolean; page?: number }) =>
    queryOptions({
      queryKey: [...refundQueries.adminAll(), params] as const,
      queryFn: () => refundApi.adminList(params),
    }),
}
