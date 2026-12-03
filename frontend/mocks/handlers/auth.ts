import { delay, http, HttpResponse } from 'msw'
import type { CurrentUser, RegisterRequest, UpdateProfileRequest } from '@/entities/session'
import { db, randomCode, uid, type MockUser } from '../db'
import { MINUTE, iso } from '../time'
import { api, currentUser, error, guarded, mockSession, validation } from '../utils'

/**
 * Tài khoản demo (mật khẩu đều là `password`):
 * - demo@datsan.vn: MEMBER + OWNER + ADMIN
 * - binh@datsan.vn: MEMBER
 * - chuaxacthuc@datsan.vn: chưa xác thực email
 * - bikhoa@datsan.vn: bị quản trị viên khóa
 * Nhập sai mật khẩu 5 lần liên tiếp → khóa đăng nhập 15 phút (429 LOGIN_TEMPORARILY_LOCKED).
 * Link trong email in ra console dạng `/verify-email#token=...`, `/reset-password#token=...` như backend.
 */

const tokenResponse = () =>
  HttpResponse.json({ accessToken: `mock-access-token-${Date.now()}`, tokenType: 'Bearer', expiresIn: 900 })

export function toCurrentUser(user: MockUser): CurrentUser {
  return {
    id: user.id,
    accountCode: user.accountCode,
    fullName: user.fullName,
    email: user.email,
    emailVerified: user.emailVerified,
    phone: user.phone,
    avatarUrl: user.avatarUrl,
    roles: user.roles,
    gender: user.gender,
    dateOfBirth: user.dateOfBirth,
    contactAddress: user.contactAddress,
  }
}

/** Mock: link trong email được in ra console để demo. Token nằm ở fragment (`#token=`) như backend. */
function issueToken(userId: string, kind: 'VERIFY' | 'RESET') {
  const token = randomCode(24)
  db.tokens.push({ token, userId, kind, expiresAt: Date.now() + (kind === 'VERIFY' ? 24 * 60 : 30) * MINUTE })
  const path = kind === 'VERIFY' ? '/verify-email' : '/reset-password'
  console.info(
    `[mock email] ${kind === 'VERIFY' ? 'Xác thực email' : 'Đặt lại mật khẩu'}: ${location.origin}${path}#token=${token}`,
  )
  return token
}

function consumeToken(token: string, kind: 'VERIFY' | 'RESET') {
  const index = db.tokens.findIndex((item) => item.token === token && item.kind === kind)
  if (index < 0) return null
  const [entry] = db.tokens.splice(index, 1)
  if (!entry || entry.expiresAt < Date.now()) return null
  return db.users.find((user) => user.id === entry.userId) ?? null
}

const normalizePhone = (phone: string) => {
  const digits = phone.replace(/[^\d+]/g, '')
  return digits.startsWith('0') ? `+84${digits.slice(1)}` : digits
}

export const authHandlers = [
  // Cookie-auth (`/auth/refresh`, `/auth/logout`) lấy CSRF token ở đây nếu chưa có cookie XSRF-TOKEN.
  http.get(api('/auth/csrf'), () =>
    HttpResponse.json({ headerName: 'X-XSRF-TOKEN', token: 'mock-csrf-token' }),
  ),

  http.post(
    api('/auth/login'),
    guarded(null, async ({ request }) => {
      await delay(400)
      const body = (await request.json()) as { email: string; password: string }
      const user = db.users.find((item) => item.email === body.email.trim().toLowerCase())
      if (user?.loginLockedUntil && user.loginLockedUntil > Date.now()) {
        const retry = Math.ceil((user.loginLockedUntil - Date.now()) / 1000)
        return HttpResponse.json(
          {
            code: 'LOGIN_TEMPORARILY_LOCKED',
            message: 'Đăng nhập tạm khóa.',
            timestamp: iso(Date.now()),
            errors: [],
          },
          { status: 429, headers: { 'Retry-After': String(retry) } },
        )
      }
      if (!user || user.password !== body.password) {
        if (user) {
          user.failedLogins += 1
          if (user.failedLogins >= 5) {
            user.failedLogins = 0
            user.loginLockedUntil = Date.now() + 15 * MINUTE
          }
        }
        return error(401, 'INVALID_CREDENTIALS', 'Email hoặc mật khẩu không đúng.')
      }
      if (user.status === 'LOCKED') return error(403, 'ACCOUNT_LOCKED', 'Tài khoản đã bị khóa.')
      user.failedLogins = 0
      user.loginLockedUntil = null
      mockSession.set(user.id)
      return tokenResponse()
    }),
  ),

  http.post(api('/auth/refresh'), () =>
    currentUser() ? tokenResponse() : error(401, 'INVALID_TOKEN', 'Phiên đăng nhập đã hết hạn.'),
  ),

  http.post(api('/auth/logout'), () => {
    mockSession.set(null)
    return new HttpResponse(null, { status: 204 })
  }),

  http.post(
    api('/auth/register'),
    guarded(null, async ({ request }) => {
      await delay(500)
      const body = (await request.json()) as RegisterRequest
      const email = body.email.trim().toLowerCase()
      const phone = normalizePhone(body.phone)
      if (db.users.some((user) => user.email === email))
        return error(409, 'EMAIL_ALREADY_EXISTS', 'Email đã được sử dụng.', [
          { field: 'email', code: 'EMAIL_ALREADY_EXISTS', message: 'Email này đã có tài khoản.' },
        ])
      if (db.users.some((user) => user.phone === phone))
        return error(409, 'PHONE_ALREADY_EXISTS', 'Số điện thoại đã được sử dụng.', [
          { field: 'phone', code: 'PHONE_ALREADY_EXISTS', message: 'Số điện thoại này đã có tài khoản.' },
        ])
      const user: MockUser = {
        id: uid(),
        accountCode: `TK${String(db.users.length + 1).padStart(6, '0')}`,
        fullName: body.fullName.trim(),
        email,
        password: body.password,
        emailVerified: false,
        phone,
        avatarUrl: null,
        roles: ['MEMBER'],
        gender: body.gender,
        dateOfBirth: body.dateOfBirth,
        contactAddress: body.contactAddress,
        status: 'ACTIVE',
        lockReason: null,
        lockedAt: null,
        createdAt: iso(Date.now()),
        failedLogins: 0,
        loginLockedUntil: null,
      }
      db.users.push(user)
      issueToken(user.id, 'VERIFY')
      return HttpResponse.json({ status: 'PENDING_EMAIL_VERIFICATION', email }, { status: 201 })
    }),
  ),

  http.post(
    api('/auth/email-verifications'),
    guarded(null, async ({ request }) => {
      const { token } = (await request.json()) as { token: string }
      const user = consumeToken(token, 'VERIFY')
      if (!user)
        return error(400, 'EMAIL_VERIFICATION_TOKEN_INVALID', 'Link xác thực không hợp lệ hoặc đã hết hạn.')
      user.emailVerified = true
      return new HttpResponse(null, { status: 204 })
    }),
  ),

  http.post(
    api('/auth/email-verification-requests'),
    guarded(null, async ({ request }) => {
      await delay(300)
      const { email } = (await request.json()) as { email: string }
      const user = db.users.find((item) => item.email === email.trim().toLowerCase())
      if (user && !user.emailVerified) issueToken(user.id, 'VERIFY')
      return new HttpResponse(null, { status: 202 })
    }),
  ),

  http.post(
    api('/auth/password-reset-requests'),
    guarded(null, async ({ request }) => {
      await delay(300)
      const { email } = (await request.json()) as { email: string }
      const user = db.users.find((item) => item.email === email.trim().toLowerCase())
      if (user) issueToken(user.id, 'RESET')
      return new HttpResponse(null, { status: 202 })
    }),
  ),

  http.post(
    api('/auth/password-resets'),
    guarded(null, async ({ request }) => {
      const { token, newPassword } = (await request.json()) as { token: string; newPassword: string }
      const user = consumeToken(token, 'RESET')
      if (!user)
        return error(
          400,
          'PASSWORD_RESET_TOKEN_INVALID',
          'Link đặt lại mật khẩu không hợp lệ hoặc đã hết hạn.',
        )
      user.password = newPassword
      user.failedLogins = 0
      user.loginLockedUntil = null
      // Như backend: thu hồi mọi phiên của tài khoản, không cấp phiên mới.
      if (mockSession.userId() === user.id) mockSession.set(null)
      return new HttpResponse(null, { status: 204 })
    }),
  ),

  http.get(
    api('/users/me'),
    guarded('MEMBER', ({ user }) => HttpResponse.json(toCurrentUser(user))),
  ),

  http.get(
    api('/users/me/sign-in-methods'),
    guarded('MEMBER', () => HttpResponse.json({ hasPassword: true, providers: [] })),
  ),

  http.patch(
    api('/users/me'),
    guarded('MEMBER', async ({ request, user }) => {
      await delay(300)
      const body = (await request.json()) as UpdateProfileRequest
      if (body.phone) {
        const phone = normalizePhone(body.phone)
        if (db.users.some((item) => item.phone === phone && item.id !== user.id))
          return error(409, 'PHONE_ALREADY_EXISTS', 'Số điện thoại đã được sử dụng.', [
            { field: 'phone', code: 'PHONE_ALREADY_EXISTS', message: 'Số điện thoại này đã có tài khoản.' },
          ])
        user.phone = phone
      }
      if (body.fullName !== undefined) user.fullName = body.fullName.trim()
      if (body.gender !== undefined) user.gender = body.gender
      if (body.dateOfBirth !== undefined) user.dateOfBirth = body.dateOfBirth
      if (body.contactAddress !== undefined) user.contactAddress = body.contactAddress
      if (body.avatarUploadId !== undefined) {
        user.avatarUrl = body.avatarUploadId
          ? (db.uploads.find((upload) => upload.id === body.avatarUploadId)?.url ?? null)
          : null
      }
      return HttpResponse.json(toCurrentUser(user))
    }),
  ),

  http.post(
    api('/users/me/password-changes'),
    guarded('MEMBER', async ({ request, user }) => {
      await delay(300)
      const body = (await request.json()) as { currentPassword: string; newPassword: string }
      if (body.currentPassword !== user.password)
        return validation('currentPassword', 'INVALID_CREDENTIALS', 'Mật khẩu hiện tại không đúng.')
      user.password = body.newPassword
      // Như backend: đổi mật khẩu thu hồi mọi phiên, kể cả phiên hiện tại.
      mockSession.set(null)
      return new HttpResponse(null, { status: 204 })
    }),
  ),
]
