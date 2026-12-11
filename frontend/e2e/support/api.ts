import { randomUUID } from 'node:crypto'
import { E2E } from './env.ts'
import { parsePaymentLink, sendIpn } from './vnpay.ts'

/** Gọi thẳng API backend để dựng dữ liệu cho test, không qua giao diện. */

export interface Account {
  email: string
  password: string
}

export interface BookingSummary {
  id: string
  bookingCode: string
  status: string
}

async function call<T>(method: string, path: string, options: { token?: string; body?: unknown } = {}) {
  const headers: Record<string, string> = {
    // Các endpoint xác thực bằng cookie kiểm tra Origin (CookieAuthOriginFilter).
    Origin: E2E.appUrl,
  }
  if (options.token) headers.Authorization = `Bearer ${options.token}`
  if (options.body !== undefined) headers['Content-Type'] = 'application/json'
  if (method === 'POST' && path === '/bookings') headers['Idempotency-Key'] = randomUUID()

  const response = await fetch(`${E2E.apiUrl}/api/v1${path}`, {
    method,
    headers,
    body: options.body === undefined ? undefined : JSON.stringify(options.body),
  })
  const text = await response.text()
  if (!response.ok) throw new Error(`${method} ${path} → ${response.status}: ${text}`)
  return (text ? JSON.parse(text) : undefined) as T
}

export async function register(account: Account, fullName: string, phone: string): Promise<void> {
  await call('POST', '/auth/register', {
    body: {
      fullName,
      gender: 'MALE',
      dateOfBirth: '1995-05-05',
      contactAddress: 'Hà Nội',
      email: account.email,
      phone,
      password: account.password,
    },
  })
}

export async function login(account: Account): Promise<string> {
  const token = await call<{ accessToken: string }>('POST', '/auth/login', {
    body: { email: account.email, password: account.password },
  })
  return token.accessToken
}

export const apiGet = <T>(token: string, path: string) => call<T>('GET', path, { token })
export const apiPost = <T>(token: string, path: string, body: unknown) => call<T>('POST', path, { token, body })
export const apiPut = <T>(token: string, path: string, body: unknown) => call<T>('PUT', path, { token, body })

/** Thành viên tạo đơn HOLD (giữ chỗ 5 phút) trên một khung giờ. */
export function createBooking(token: string, courtId: string, startAt: string, endAt: string) {
  return apiPost<BookingSummary>(token, '/bookings', { courtId, startAt, endAt, note: 'Tạo bởi test E2E' })
}

/** Thành viên tạo link VNPAY rồi "VNPAY" gửi IPN thành công: đơn chuyển PAID. */
export async function payBooking(token: string, bookingId: string): Promise<void> {
  const request = await apiPost<{ paymentUrl: string }>(token, `/bookings/${bookingId}/payment-requests`, {})
  await sendIpn(parsePaymentLink(request.paymentUrl))
}

export const getBooking = (token: string, bookingId: string) =>
  apiGet<BookingSummary>(token, `/bookings/${bookingId}`)
