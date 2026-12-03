/** Nguồn duy nhất cho đường dẫn. Không viết cứng chuỗi URL trong component. */
export const routes = {
  home: '/',
  venues: '/venues',
  map: '/map',
  featured: '/featured',
  venueDetail: (venueId: string) => `/venues/${venueId}`,
  login: '/login',
  register: '/register',
  /** Link trong email xác thực: `/verify-email#token=...` (backend tạo). */
  verifyEmail: '/verify-email',
  forgotPassword: '/forgot-password',
  /** Link trong email đặt lại mật khẩu: `/reset-password#token=...` (backend tạo). */
  resetPassword: '/reset-password',
  /** Backend redirect về đây sau khi đăng nhập Google thành công (`datsan.auth.oauth2.success-path`). */
  authCallback: '/auth/callback',
  /** Bắt đầu đăng nhập Google. Là route của backend (qua proxy), phải điều hướng cả trang. */
  googleLogin: '/oauth2/authorization/google',
  profile: '/me',
  ownerApplication: '/me/owner-application',
  bookings: '/me/bookings',
  bookingDetail: (bookingId: string) => `/me/bookings/${bookingId}`,
  bookingPayment: (bookingId: string) => `/me/bookings/${bookingId}/payment`,
  reports: '/me/reports',
  owner: {
    root: '/owner',
    venue: '/owner/venue',
    courts: '/owner/courts',
    pricing: '/owner/pricing',
    bookings: '/owner/bookings',
    schedule: '/owner/schedule',
    refunds: '/owner/refunds',
    statistics: '/owner/statistics',
    statements: '/owner/statements',
    blacklist: '/owner/blacklist',
    offers: '/owner/offers',
  },
  admin: {
    root: '/admin',
    ownerApplications: '/admin/owner-applications',
    users: '/admin/users',
    refunds: '/admin/refunds',
    content: '/admin/content',
    reports: '/admin/reports',
  },
} as const
