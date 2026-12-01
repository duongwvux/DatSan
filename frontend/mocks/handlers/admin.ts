import { delay, http, HttpResponse } from 'msw'
import type {
  AdminOwnerApplication,
  OwnerApplication,
  OwnerApplicationDecisionRequest,
  OwnerApplicationRequest,
  OwnerApplicationStatus,
} from '@/entities/owner-application'
import type { ContentDecisionRequest, ContentStatus } from '@/entities/offer'
import type { CreateReportRequest, Report } from '@/entities/report'
import type { RefundResolutionRequest } from '@/entities/refund'
import type { AdminUser } from '@/entities/user'
import { db, uid, type MockApplication, type MockReport, type MockUser } from '../db'
import { findUser, notify, sportName, toRefundListItem } from '../logic'
import { iso } from '../time'
import { api, error, guarded, notFound, paginate, param, validation } from '../utils'
import { toDiscountCode } from './owner'
import { toAnnouncement } from './venues'

function toApplication(app: MockApplication): OwnerApplication {
  return {
    id: app.id,
    status: app.status,
    proposedVenueName: app.data.proposedVenueName,
    proposedVenueAddress: app.data.proposedVenueAddress,
    businessName: app.data.businessName,
    submittedAt: app.submittedAt,
    decidedAt: app.decidedAt,
    rejectionReason: app.rejectionReason,
  }
}

function toAdminApplication(app: MockApplication): AdminOwnerApplication {
  const applicant = findUser(app.applicantId)
  const { sportIds, ...detail } = app.data
  return {
    ...toApplication(app),
    applicant: {
      id: app.applicantId,
      fullName: applicant?.fullName ?? '',
      email: applicant?.email ?? '',
      accountCode: applicant?.accountCode ?? '',
    },
    detail: { ...detail, sportNames: sportIds.map(sportName) },
    documents: app.documents.map((doc) => {
      const upload = db.uploads.find((item) => item.id === doc.uploadId)
      return {
        type: doc.type,
        fileName: upload?.fileName ?? 'giay-to.pdf',
        url: upload?.url ?? '/images/badminton-hall.jpg',
      }
    }),
  }
}

function toAdminUser(user: MockUser): AdminUser {
  return {
    id: user.id,
    accountCode: user.accountCode,
    fullName: user.fullName,
    email: user.email,
    phone: user.phone,
    roles: user.roles,
    status: user.status,
    lockReason: user.lockReason,
    lockedAt: user.lockedAt,
    createdAt: user.createdAt,
  }
}

function toReport(report: MockReport, withReporter: boolean): Report {
  const booking = db.bookings.find((item) => item.id === report.relatedBookingId)
  const reporter = findUser(report.reporterId)
  return {
    id: report.id,
    title: report.title,
    content: report.content,
    relatedBookingCode: booking?.bookingCode ?? null,
    attachments: report.attachmentIds.map((id) => {
      const upload = db.uploads.find((item) => item.id === id)
      return { fileName: upload?.fileName ?? 'tep', url: upload?.url ?? null }
    }),
    status: report.status,
    createdAt: report.createdAt,
    resolution: report.resolution,
    reporter:
      withReporter && reporter
        ? { fullName: reporter.fullName, accountCode: reporter.accountCode }
        : undefined,
  }
}

export const adminHandlers = [
  /* ---------- Hồ sơ chủ sân: phía thành viên ---------- */
  http.post(
    api('/owner-applications'),
    guarded('MEMBER', async ({ request, user }) => {
      await delay(600)
      if (user.roles.includes('OWNER'))
        return error(409, 'OWNER_VENUE_LIMIT', 'Mỗi chủ sân chỉ quản lý một địa điểm.')
      if (db.applications.some((app) => app.applicantId === user.id && app.status === 'PENDING'))
        return error(409, 'OWNER_APPLICATION_PENDING', 'Bạn đang có hồ sơ chờ duyệt.')
      const body = (await request.json()) as OwnerApplicationRequest
      const { documents, ...data } = body
      const app: MockApplication = {
        id: uid(),
        applicantId: user.id,
        status: 'PENDING',
        data,
        documents,
        submittedAt: iso(Date.now()),
        decidedAt: null,
        rejectionReason: null,
      }
      db.applications.push(app)
      return HttpResponse.json(toApplication(app), { status: 201 })
    }),
  ),
  http.get(
    api('/owner-applications/me'),
    guarded('MEMBER', ({ user }) => {
      const app = db.applications
        .filter((item) => item.applicantId === user.id)
        .sort((a, b) => b.submittedAt.localeCompare(a.submittedAt))[0]
      return app ? HttpResponse.json(toApplication(app)) : notFound()
    }),
  ),

  /* ---------- Hồ sơ chủ sân: quản trị viên ---------- */
  http.get(
    api('/admin/owner-applications'),
    guarded('ADMIN', ({ request }) => {
      const url = new URL(request.url)
      const status = url.searchParams.get('status') as OwnerApplicationStatus | null
      const items = db.applications
        .filter((app) => !status || app.status === status)
        .sort((a, b) => b.submittedAt.localeCompare(a.submittedAt))
        .map(toAdminApplication)
      return HttpResponse.json(paginate(items, url))
    }),
  ),
  http.get(
    api('/admin/owner-applications/:id'),
    guarded('ADMIN', ({ params }) => {
      const app = db.applications.find((item) => item.id === param(params, 'id'))
      return app ? HttpResponse.json(toAdminApplication(app)) : notFound()
    }),
  ),
  http.post(
    api('/admin/owner-applications/:id/decisions'),
    guarded('ADMIN', async ({ params, request }) => {
      await delay(400)
      const app = db.applications.find((item) => item.id === param(params, 'id'))
      if (!app) return notFound()
      if (app.status !== 'PENDING') return error(409, 'BOOKING_INVALID_STATE', 'Hồ sơ đã được xử lý.')
      const body = (await request.json()) as OwnerApplicationDecisionRequest
      if (body.decision === 'REJECTED' && !body.reason?.trim())
        return validation('reason', 'REQUIRED', 'Vui lòng nhập lý do từ chối.')
      app.status = body.decision
      app.decidedAt = iso(Date.now())
      app.rejectionReason = body.decision === 'REJECTED' ? body.reason!.trim() : null
      const applicant = findUser(app.applicantId)
      if (body.decision === 'APPROVED' && applicant) {
        if (!applicant.roles.includes('OWNER')) applicant.roles.push('OWNER')
        // Tạo địa điểm và tài khoản nhận tiền từ dữ liệu hồ sơ trong cùng thao tác.
        db.venues.push({
          id: uid(),
          ownerId: applicant.id,
          name: app.data.proposedVenueName,
          address: app.data.proposedVenueAddress,
          district: 'Cầu Giấy',
          description: app.data.facilityDescription,
          location: null,
          amenities: [],
          imageUrls: [],
          featured: false,
          payout: {
            bankName: app.data.bankName,
            bankBin: '970422',
            accountNumber: app.data.bankAccountNumber,
            accountHolder: app.data.bankAccountHolder,
          },
          baseRating: 0,
          baseRatingCount: 0,
          createdAt: iso(Date.now()),
        })
      }
      notify(
        app.applicantId,
        'OWNER_APPLICATION_DECIDED',
        body.decision === 'APPROVED' ? 'Hồ sơ chủ sân đã được duyệt' : 'Hồ sơ chủ sân bị từ chối',
        body.decision === 'APPROVED'
          ? 'Bạn đã có thể quản lý địa điểm của mình.'
          : `Lý do: ${app.rejectionReason}`,
        body.decision === 'APPROVED' ? '/owner' : '/me/owner-application',
      )
      return HttpResponse.json(toAdminApplication(app))
    }),
  ),

  /* ---------- Người dùng ---------- */
  http.get(
    api('/admin/users'),
    guarded('ADMIN', ({ request }) => {
      const url = new URL(request.url)
      const q = url.searchParams.get('q')?.trim().toLowerCase()
      const items = db.users
        .filter(
          (user) =>
            !q ||
            `${user.fullName} ${user.email} ${user.accountCode} ${user.phone ?? ''}`
              .toLowerCase()
              .includes(q),
        )
        .map(toAdminUser)
      return HttpResponse.json(paginate(items, url, 10))
    }),
  ),
  http.post(
    api('/admin/users/:userId/locks'),
    guarded('ADMIN', async ({ params, request, user: admin }) => {
      const target = findUser(param(params, 'userId'))
      if (!target) return notFound()
      if (target.id === admin.id) return error(409, 'ACCESS_DENIED', 'Không thể tự khóa tài khoản của mình.')
      const { reason } = (await request.json()) as { reason: string }
      if (!reason?.trim()) return validation('reason', 'REQUIRED', 'Vui lòng nhập lý do khóa.')
      target.status = 'LOCKED'
      target.lockReason = reason.trim()
      target.lockedAt = iso(Date.now())
      return HttpResponse.json(toAdminUser(target))
    }),
  ),
  http.delete(
    api('/admin/users/:userId/locks'),
    guarded('ADMIN', ({ params }) => {
      const target = findUser(param(params, 'userId'))
      if (!target) return notFound()
      target.status = 'ACTIVE'
      target.lockReason = null
      target.lockedAt = null
      return new HttpResponse(null, { status: 204 })
    }),
  ),

  /* ---------- Hoàn tiền quá hạn ---------- */
  http.get(
    api('/admin/refunds'),
    guarded('ADMIN', ({ request }) => {
      const url = new URL(request.url)
      const escalated = url.searchParams.get('escalated') === 'true'
      const items = db.refunds
        .filter((refund) => !escalated || refund.escalatedAt)
        .sort(
          (a, b) =>
            (a.resolution ? 1 : 0) - (b.resolution ? 1 : 0) ||
            (a.escalatedAt ?? '').localeCompare(b.escalatedAt ?? ''),
        )
        .map(toRefundListItem)
      return HttpResponse.json(paginate(items, url))
    }),
  ),
  http.post(
    api('/admin/refunds/:refundId/resolutions'),
    guarded('ADMIN', async ({ params, request }) => {
      const refund = db.refunds.find((item) => item.id === param(params, 'refundId'))
      if (!refund || !refund.escalatedAt) return notFound()
      const body = (await request.json()) as RefundResolutionRequest
      if (!body.note?.trim()) return validation('note', 'REQUIRED', 'Vui lòng ghi kết quả xử lý.')
      refund.resolution = {
        note: body.note.trim(),
        contactedParties: body.contactedParties,
        resolvedAt: iso(Date.now()),
      }
      return HttpResponse.json(toRefundListItem(refund))
    }),
  ),

  /* ---------- Duyệt nội dung (nên có) ---------- */
  http.get(
    api('/admin/discount-codes'),
    guarded('ADMIN', ({ request }) => {
      const url = new URL(request.url)
      const status = (url.searchParams.get('status') ?? 'PENDING') as ContentStatus
      return HttpResponse.json(
        paginate(db.discountCodes.filter((code) => code.status === status).map(toDiscountCode), url, 100),
      )
    }),
  ),
  http.get(
    api('/admin/announcements'),
    guarded('ADMIN', ({ request }) => {
      const url = new URL(request.url)
      const status = (url.searchParams.get('status') ?? 'PENDING') as ContentStatus
      return HttpResponse.json(
        paginate(db.announcements.filter((item) => item.status === status).map(toAnnouncement), url, 100),
      )
    }),
  ),
  http.post(
    api('/admin/discount-codes/:id/decisions'),
    guarded('ADMIN', async ({ params, request }) => {
      const code = db.discountCodes.find((item) => item.id === param(params, 'id'))
      if (!code) return notFound()
      const body = (await request.json()) as ContentDecisionRequest
      if (body.decision === 'REJECTED' && !body.reason?.trim())
        return validation('reason', 'REQUIRED', 'Vui lòng nhập lý do.')
      code.status = body.decision
      code.rejectionReason = body.decision === 'REJECTED' ? body.reason!.trim() : null
      const venue = db.venues.find((item) => item.id === code.venueId)
      notify(
        venue?.ownerId,
        'CONTENT_DECIDED',
        `Mã ${code.code} ${body.decision === 'APPROVED' ? 'đã được duyệt' : 'bị từ chối'}`,
        code.rejectionReason ?? 'Mã đã áp dụng được khi đặt sân.',
        '/owner/offers',
      )
      return HttpResponse.json(toDiscountCode(code))
    }),
  ),
  http.post(
    api('/admin/announcements/:id/decisions'),
    guarded('ADMIN', async ({ params, request }) => {
      const item = db.announcements.find((entry) => entry.id === param(params, 'id'))
      if (!item) return notFound()
      const body = (await request.json()) as ContentDecisionRequest
      if (body.decision === 'REJECTED' && !body.reason?.trim())
        return validation('reason', 'REQUIRED', 'Vui lòng nhập lý do.')
      item.status = body.decision
      item.rejectionReason = body.decision === 'REJECTED' ? body.reason!.trim() : null
      item.approvedAt = body.decision === 'APPROVED' ? iso(Date.now()) : null
      const venue = db.venues.find((entry) => entry.id === item.venueId)
      notify(
        venue?.ownerId,
        'CONTENT_DECIDED',
        `Thông báo "${item.title}" ${body.decision === 'APPROVED' ? 'đã được duyệt' : 'bị từ chối'}`,
        item.rejectionReason ?? 'Thông báo đã hiển thị trên trang Nổi bật.',
        '/owner/offers',
      )
      return HttpResponse.json(toAnnouncement(item))
    }),
  ),

  /* ---------- Báo cáo / khiếu nại (nên có) ---------- */
  http.post(
    api('/reports'),
    guarded('MEMBER', async ({ request, user }) => {
      await delay(400)
      const body = (await request.json()) as CreateReportRequest
      if (!body.title?.trim() || !body.content?.trim())
        return validation('content', 'REQUIRED', 'Vui lòng nhập tiêu đề và nội dung.')
      const report: MockReport = {
        id: uid(),
        reporterId: user.id,
        title: body.title.trim(),
        content: body.content.trim(),
        relatedBookingId: body.relatedBookingId ?? null,
        attachmentIds: body.attachmentUploadIds,
        status: 'OPEN',
        createdAt: iso(Date.now()),
        resolution: null,
      }
      db.reports.push(report)
      return HttpResponse.json(toReport(report, false), { status: 201 })
    }),
  ),
  http.get(
    api('/reports/me'),
    guarded('MEMBER', ({ request, user }) => {
      const items = db.reports
        .filter((report) => report.reporterId === user.id)
        .sort((a, b) => b.createdAt.localeCompare(a.createdAt))
        .map((report) => toReport(report, false))
      return HttpResponse.json(paginate(items, new URL(request.url), 50))
    }),
  ),
  http.get(
    api('/admin/reports'),
    guarded('ADMIN', ({ request }) => {
      const url = new URL(request.url)
      const status = url.searchParams.get('status') ?? 'OPEN'
      const items = db.reports
        .filter((report) => report.status === status)
        .sort((a, b) => b.createdAt.localeCompare(a.createdAt))
        .map((report) => toReport(report, true))
      return HttpResponse.json(paginate(items, url, 50))
    }),
  ),
  http.post(
    api('/admin/reports/:id/resolutions'),
    guarded('ADMIN', async ({ params, request }) => {
      const report = db.reports.find((item) => item.id === param(params, 'id'))
      if (!report) return notFound()
      const { note } = (await request.json()) as { note: string }
      if (!note?.trim()) return validation('note', 'REQUIRED', 'Vui lòng ghi kết quả xử lý.')
      report.status = 'RESOLVED'
      report.resolution = { note: note.trim(), resolvedAt: iso(Date.now()) }
      notify(report.reporterId, 'SYSTEM', 'Báo cáo của bạn đã được xử lý', note.trim(), '/me/reports')
      return HttpResponse.json(toReport(report, true))
    }),
  ),
]
