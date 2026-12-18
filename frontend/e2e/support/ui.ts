import { expect, type Page } from '@playwright/test'
import type { Account } from './api.ts'

/** Đăng nhập qua form như người dùng thật; phiên được giữ bằng cookie refresh khi chuyển trang. */
export async function loginViaUi(page: Page, account: Account): Promise<void> {
  await page.goto('/login')
  await page.getByLabel('Email').fill(account.email)
  await page.getByLabel('Mật khẩu').fill(account.password)
  await page.getByRole('button', { name: 'Đăng nhập', exact: true }).click()
  await expect(page).not.toHaveURL(/\/login/)
}

/** Ô 30 phút trên lưới lịch: aria-label dạng "Sân E2E 1, 08:00–08:30, …". */
export function slotCell(page: Page, courtName: string, start: string) {
  return page.getByRole('gridcell', { name: new RegExp(`^${escapeRegExp(courtName)}, ${start}–`) })
}

function escapeRegExp(value: string) {
  return value.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')
}
