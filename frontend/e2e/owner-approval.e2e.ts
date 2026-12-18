import { expect, test } from '@playwright/test'
import { createBooking, getBooking, login, payBooking } from './support/api.ts'
import { at, loadSeed } from './support/seed.ts'
import { loginViaUi } from './support/ui.ts'

/** Luồng 3 — UC-12 (B-05): chủ sân duyệt đơn đã thanh toán. */
test('chủ sân duyệt đơn đã thanh toán và thành viên thấy đơn đã xác nhận', async ({ page }) => {
  const seed = loadSeed()
  const memberToken = await login(seed.member)
  const booking = await createBooking(memberToken, seed.courtId, at(seed, '14:00'), at(seed, '15:00'))
  await payBooking(memberToken, booking.id)
  expect((await getBooking(memberToken, booking.id)).status).toBe('PAID')

  await loginViaUi(page, seed.owner)
  await page.goto('/owner/bookings')
  const row = page.getByRole('article').filter({ hasText: booking.bookingCode })
  await expect(row.getByText('Chờ chủ sân xác nhận')).toBeVisible()

  await row.getByRole('button', { name: 'Duyệt' }).click()
  const dialog = page.getByRole('dialog', { name: `Duyệt đơn ${booking.bookingCode}?` })
  await expect(dialog).toBeVisible()
  await dialog.getByRole('button', { name: 'Xác nhận' }).click()

  await expect(dialog).toBeHidden()
  await expect(row.getByText('Đã xác nhận')).toBeVisible()
  await expect(row.getByRole('button', { name: 'Duyệt' })).toHaveCount(0)

  expect((await getBooking(memberToken, booking.id)).status).toBe('CONFIRMED')

  // Thành viên mở chi tiết đơn và thấy trạng thái mới.
  await page.context().clearCookies()
  await loginViaUi(page, seed.member)
  await page.goto(`/me/bookings/${booking.id}`)
  await expect(page.getByText('Đã xác nhận').first()).toBeVisible()
})
