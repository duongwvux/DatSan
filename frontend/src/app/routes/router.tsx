import type { ComponentType } from 'react'
import { createBrowserRouter, Navigate } from 'react-router'
import { MainLayout } from '@/app/layouts/main-layout'
import { HomePage } from '@/pages/home'
import { routes } from '@/shared/config'
import { RequireAuth } from './require-auth'

/**
 * Bảng route trung tâm. Đường dẫn khớp `shared/config/routes.ts`.
 * Mọi trang trừ trang chủ đều lazy-load để tách bundle (bản đồ, biểu đồ, khu vực chủ sân/admin).
 */
function page<M>(load: () => Promise<M>, pick: (module: M) => ComponentType) {
  return async () => ({ Component: pick(await load()) })
}

const notFound = page(
  () => import('@/pages/not-found'),
  (m) => m.NotFoundPage,
)

export const router = createBrowserRouter([
  {
    // Các trang xác thực dùng chung khung chia đôi (form + ảnh sân).
    lazy: page(
      () => import('@/app/layouts/auth-layout'),
      (m) => m.AuthLayout,
    ),
    children: [
      {
        path: routes.login,
        lazy: page(
          () => import('@/pages/login'),
          (m) => m.LoginPage,
        ),
      },
      {
        path: routes.register,
        lazy: page(
          () => import('@/pages/register'),
          (m) => m.RegisterPage,
        ),
      },
      {
        path: routes.verifyEmail,
        lazy: page(
          () => import('@/pages/verify-email'),
          (m) => m.VerifyEmailPage,
        ),
      },
      {
        path: routes.forgotPassword,
        lazy: page(
          () => import('@/pages/forgot-password'),
          (m) => m.ForgotPasswordPage,
        ),
      },
      {
        path: routes.resetPassword,
        lazy: page(
          () => import('@/pages/reset-password'),
          (m) => m.ResetPasswordPage,
        ),
      },
      {
        path: routes.authCallback,
        lazy: page(
          () => import('@/pages/auth-callback'),
          (m) => m.AuthCallbackPage,
        ),
      },
    ],
  },
  {
    element: <MainLayout />,
    children: [
      { index: true, element: <HomePage /> },
      {
        path: 'venues',
        lazy: page(
          () => import('@/pages/venues'),
          (m) => m.VenuesPage,
        ),
      },
      {
        path: 'venues/:venueId',
        lazy: page(
          () => import('@/pages/venue-detail'),
          (m) => m.VenueDetailPage,
        ),
      },
      {
        path: 'map',
        lazy: page(
          () => import('@/pages/venues-map'),
          (m) => m.MapPage,
        ),
      },
      {
        path: 'featured',
        lazy: page(
          () => import('@/pages/featured'),
          (m) => m.FeaturedPage,
        ),
      },
      {
        path: 'me',
        element: <RequireAuth />,
        children: [
          {
            index: true,
            lazy: page(
              () => import('@/pages/profile'),
              (m) => m.ProfilePage,
            ),
          },
          {
            path: 'owner-application',
            lazy: page(
              () => import('@/pages/owner-application'),
              (m) => m.OwnerApplicationPage,
            ),
          },
          {
            path: 'bookings',
            lazy: page(
              () => import('@/pages/my-bookings'),
              (m) => m.MyBookingsPage,
            ),
          },
          {
            path: 'bookings/:bookingId',
            lazy: page(
              () => import('@/pages/booking-detail'),
              (m) => m.BookingDetailPage,
            ),
          },
          {
            path: 'bookings/:bookingId/payment',
            lazy: page(
              () => import('@/pages/payment'),
              (m) => m.PaymentPage,
            ),
          },
          {
            path: 'reports',
            lazy: page(
              () => import('@/pages/my-reports'),
              (m) => m.MyReportsPage,
            ),
          },
        ],
      },
      { path: '*', lazy: notFound },
    ],
  },
  {
    path: routes.owner.root,
    element: <RequireAuth roles={['OWNER']} />,
    children: [
      {
        lazy: page(
          () => import('@/app/layouts/owner-layout'),
          (m) => m.OwnerLayout,
        ),
        children: [
          {
            index: true,
            lazy: page(
              () => import('@/pages/owner/overview'),
              (m) => m.OwnerOverviewPage,
            ),
          },
          {
            path: 'venue',
            lazy: page(
              () => import('@/pages/owner/venue'),
              (m) => m.OwnerVenuePage,
            ),
          },
          {
            path: 'courts',
            lazy: page(
              () => import('@/pages/owner/courts'),
              (m) => m.OwnerCourtsPage,
            ),
          },
          {
            path: 'pricing',
            lazy: page(
              () => import('@/pages/owner/pricing'),
              (m) => m.OwnerPricingPage,
            ),
          },
          {
            path: 'bookings',
            lazy: page(
              () => import('@/pages/owner/bookings'),
              (m) => m.OwnerBookingsPage,
            ),
          },
          {
            path: 'schedule',
            lazy: page(
              () => import('@/pages/owner/schedule'),
              (m) => m.OwnerSchedulePage,
            ),
          },
          {
            path: 'refunds',
            lazy: page(
              () => import('@/pages/owner/refunds'),
              (m) => m.OwnerRefundsPage,
            ),
          },
          {
            path: 'statistics',
            lazy: page(
              () => import('@/pages/owner/statistics'),
              (m) => m.OwnerStatisticsPage,
            ),
          },
          {
            path: 'statements',
            lazy: page(
              () => import('@/pages/owner/statements'),
              (m) => m.OwnerStatementsPage,
            ),
          },
          {
            path: 'blacklist',
            lazy: page(
              () => import('@/pages/owner/blacklist'),
              (m) => m.OwnerBlacklistPage,
            ),
          },
          {
            path: 'offers',
            lazy: page(
              () => import('@/pages/owner/offers'),
              (m) => m.OwnerOffersPage,
            ),
          },
          { path: '*', lazy: notFound },
        ],
      },
    ],
  },
  {
    path: routes.admin.root,
    element: <RequireAuth roles={['ADMIN']} />,
    children: [
      {
        lazy: page(
          () => import('@/app/layouts/admin-layout'),
          (m) => m.AdminLayout,
        ),
        children: [
          { index: true, element: <Navigate to={routes.admin.ownerApplications} replace /> },
          {
            path: 'owner-applications',
            lazy: page(
              () => import('@/pages/admin/owner-applications'),
              (m) => m.AdminOwnerApplicationsPage,
            ),
          },
          {
            path: 'users',
            lazy: page(
              () => import('@/pages/admin/users'),
              (m) => m.AdminUsersPage,
            ),
          },
          {
            path: 'refunds',
            lazy: page(
              () => import('@/pages/admin/refunds'),
              (m) => m.AdminRefundsPage,
            ),
          },
          {
            path: 'content',
            lazy: page(
              () => import('@/pages/admin/content'),
              (m) => m.AdminContentPage,
            ),
          },
          {
            path: 'reports',
            lazy: page(
              () => import('@/pages/admin/reports'),
              (m) => m.AdminReportsPage,
            ),
          },
          { path: '*', lazy: notFound },
        ],
      },
    ],
  },
])
