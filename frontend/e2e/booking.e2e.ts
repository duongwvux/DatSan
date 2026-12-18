import { expect, test } from '@playwright/test'
import { getBooking, login } from './support/api.ts'
import { loadSeed } from './support/seed.ts'
import { loginViaUi, slotCell } from './support/ui.ts'

/** Luồng 1 — UC-05 (B-01): thành viên chọn giờ trên lịch sân và giữ chỗ. */
test('thành viên chọn khung giờ trống và giữ chỗ thành công', async ({ page }) => {
  const seed = loadSeed()

  await loginViaUi(page, seed.member)
  await page.goto(`/venues/${seed.venueId}`)
  await expect(page.getByRole('heading', { name: seed.venueName })).toBeVisible()

  await page.getByLabel('Ngày chơi').fill(seed.playDate)
  const first = slotCell(page, seed.courtName, '08:00')
  await expect(first).toBeEnabled()
  // Bấm một ô trống: lưới tự chọn luôn ô kế tiếp để đủ 60 phút tối thiểu.
  await first.click()
  await expect(first).toHaveAttribute('aria-pressed', 'true')
  await expect(slotCell(page, seed.courtName, '08:30')).toHaveAttribute('aria-pressed', 'true')

  // Báo giá từ backend: 1 giờ × 100.000 đ.
  await expect(page.getByText(/100\.000/).first()).toBeVisible()
  await page.getByRole('button', { name: 'Tiếp tục' }).click()
  await expect(page.getByRole('heading', { name: 'Xem lại đơn đặt' })).toBeVisible()
  await page.getByRole('button', { name: 'Xác nhận và giữ chỗ' }).click()

  // Tạo đơn xong chuyển sang trang thanh toán của đơn, đơn ở trạng thái HOLD.
  await expect(page).toHaveURL(/\/me\/bookings\/[0-9a-f-]{36}\/payment$/)
  await expect(page.getByRole('button', { name: /Thanh toán .* qua VNPAY/ })).toBeVisible()

  const bookingId = page.url().match(/bookings\/([0-9a-f-]{36})/)![1]!
  const booking = await getBooking(await login(seed.member), bookingId)
  expect(booking.status).toBe('HOLD')

  // Khung giờ vừa giữ không còn chọn được trên lịch (chống đặt trùng).
  await page.goto(`/venues/${seed.venueId}`)
  await page.getByLabel('Ngày chơi').fill(seed.playDate)
  await expect(slotCell(page, seed.courtName, '08:00')).toBeDisabled()
  await expect(slotCell(page, seed.courtName, '08:30')).toBeDisabled()
})
