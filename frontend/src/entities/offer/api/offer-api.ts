import { queryOptions } from '@tanstack/react-query'
import { http, type PageResponse } from '@/shared/api'
import type {
  Announcement,
  ContentDecisionRequest,
  ContentStatus,
  CreateAnnouncementRequest,
  CreateDiscountCodeRequest,
  DiscountCode,
} from '../model/types'

export const offerApi = {
  /** Công khai: chỉ nội dung đã duyệt và còn hạn. */
  publicAnnouncements: (params: { venueId?: string; page?: number }) =>
    http
      .get<PageResponse<Announcement>>('/announcements', { params: { ...params, size: 12 } })
      .then((res) => res.data),

  ownerDiscountCodes: () =>
    http
      .get<PageResponse<DiscountCode>>('/owner/discount-codes', { params: { size: 100 } })
      .then((res) => res.data.items),
  createDiscountCode: (body: CreateDiscountCodeRequest) =>
    http.post<DiscountCode>('/owner/discount-codes', body).then((res) => res.data),
  ownerAnnouncements: () =>
    http
      .get<PageResponse<Announcement>>('/owner/announcements', { params: { size: 100 } })
      .then((res) => res.data.items),
  createAnnouncement: (body: CreateAnnouncementRequest) =>
    http.post<Announcement>('/owner/announcements', body).then((res) => res.data),

  adminDiscountCodes: (status: ContentStatus) =>
    http
      .get<PageResponse<DiscountCode>>('/admin/discount-codes', { params: { status, size: 100 } })
      .then((res) => res.data.items),
  adminAnnouncements: (status: ContentStatus) =>
    http
      .get<PageResponse<Announcement>>('/admin/announcements', { params: { status, size: 100 } })
      .then((res) => res.data.items),
  decideDiscountCode: (id: string, body: ContentDecisionRequest) =>
    http.post<DiscountCode>(`/admin/discount-codes/${id}/decisions`, body).then((res) => res.data),
  decideAnnouncement: (id: string, body: ContentDecisionRequest) =>
    http.post<Announcement>(`/admin/announcements/${id}/decisions`, body).then((res) => res.data),
}

export const offerQueries = {
  publicAnnouncements: (params: { venueId?: string; page?: number }) =>
    queryOptions({
      queryKey: ['announcements', params] as const,
      queryFn: () => offerApi.publicAnnouncements(params),
    }),
  ownerAll: () => ['owner', 'offers'] as const,
  ownerDiscountCodes: () =>
    queryOptions({
      queryKey: [...offerQueries.ownerAll(), 'codes'] as const,
      queryFn: offerApi.ownerDiscountCodes,
    }),
  ownerAnnouncements: () =>
    queryOptions({
      queryKey: [...offerQueries.ownerAll(), 'announcements'] as const,
      queryFn: offerApi.ownerAnnouncements,
    }),
  adminAll: () => ['admin', 'content'] as const,
  adminDiscountCodes: (status: ContentStatus) =>
    queryOptions({
      queryKey: [...offerQueries.adminAll(), 'codes', status] as const,
      queryFn: () => offerApi.adminDiscountCodes(status),
    }),
  adminAnnouncements: (status: ContentStatus) =>
    queryOptions({
      queryKey: [...offerQueries.adminAll(), 'announcements', status] as const,
      queryFn: () => offerApi.adminAnnouncements(status),
    }),
}
