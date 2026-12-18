import { expect, test } from '@playwright/test'
import { createBooking, getBooking, login } from './support/api.ts'
import { at, loadSeed } from './support/seed.ts'
import { loginViaUi } from './support/ui.ts'
import { VNPAY_PAY_PAGE, parsePaymentLink, sendIpn, signedSuccess } from './support/vnpay.ts'

/**
 * Luồng 2 — UC-06 (B-02): thanh toán 100% qua VNPAY. Test đóng vai cổng VNPAY: chặn trang thanh toán,
 * gửi IPN đã ký tới backend rồi đưa trình duyệt về Return URL như VNPAY làm sau khi khách trả tiền.
 */
test('thành viên thanh toán qua VNPAY và đơn chuyển sang chờ chủ sân xác nhận', async ({ page }) => {
  const seed = loadSeed()
  const memberToken = await login(seed.member)
  const booking = await createBooking(memberToken, seed.courtId, at(seed, '10:00'), at(seed, '11:00'))

  let paymentUrl: string | undefined
  await page.route(VNPAY_PAY_PAGE, async (route) => {
    paymentUrl = route.request().url()
    const link = parsePaymentLink(paymentUrl)
    await sendIpn(link)
    // Return URL gửi lại cùng kết quả: backend phải nhận ra giao dịch đã ghi nhận, không ghi hai lần.
    await route.fulfill({ status: 302, headers: { location: `${link.returnUrl}?${signedSuccess(link)}` } })
  })

  await loginViaUi(page, seed.member)
  await page.goto(`/me/bookings/${booking.id}/payment`)
  await expect(page.getByText(booking.bookingCode)).toBeVisible()
  await page.getByRole('button', { name: /Thanh toán 100\.000.* qua VNPAY/ }).click()

  // Về từ VNPAY, đơn đã PAID nên giao diện chuyển sang chi tiết đơn.
  await expect(page).toHaveURL(new RegExp(`/me/bookings/${booking.id}$`))
  await expect(page.getByText('Chờ chủ sân xác nhận').first()).toBeVisible()

  expect(paymentUrl, 'trình duyệt phải được chuyển sang cổng VNPAY').toBeDefined()
  const link = parsePaymentLink(paymentUrl!)
  expect(link.amount).toBe(String(100_000 * 100))
  expect((await getBooking(memberToken, booking.id)).status).toBe('PAID')
})
