import { randomUUID } from 'node:crypto'
import { writeFileSync } from 'node:fs'
import pg from 'pg'
import { apiPost, apiPut, login, register, type Account } from './support/api.ts'
import { E2E } from './support/env.ts'
import { vietnamDate, type Seed } from './support/seed.ts'

/**
 * Dựng dữ liệu riêng cho mỗi lần chạy, để chạy lại nhiều lần không đụng lịch cũ:
 * - Tài khoản chủ sân và thành viên đăng ký qua API thật, rồi đánh dấu đã xác thực email trong DB
 *   (link xác thực chỉ có trong email).
 * - Chủ sân được cấp vai trò OWNER và một địa điểm ACTIVE trực tiếp trong DB, thay cho bước
 *   nộp hồ sơ và quản trị viên duyệt (không thuộc 3 luồng cần test).
 * - Sân con, giờ mở cửa, bảng giá tạo qua API chủ sân.
 */
export default async function globalSetup() {
  const runId = randomUUID().slice(0, 8)
  const owner: Account = { email: `e2e-owner-${runId}@example.com`, password: E2E.password }
  const member: Account = { email: `e2e-member-${runId}@example.com`, password: E2E.password }

  await assertBackendUp()
  await register(owner, `Chủ sân E2E ${runId}`, randomPhone())
  await register(member, `Thành viên E2E ${runId}`, randomPhone())

  const db = new pg.Client({ connectionString: E2E.databaseUrl })
  await db.connect()
  let venueId: string
  let sportId: string
  const venueName = `Sân cầu lông E2E ${runId}`
  try {
    await db.query('update users set email_verified_at = now() where normalized_email in ($1, $2)', [
      owner.email,
      member.email,
    ])
    const { rows } = await db.query<{ id: string }>('select id from users where normalized_email = $1', [owner.email])
    const ownerId = rows[0]!.id
    await db.query(`insert into user_roles (user_id, role) values ($1, 'OWNER')`, [ownerId])

    sportId = randomUUID()
    await db.query('insert into sports (id, name) values ($1, $2)', [sportId, `Cầu lông E2E ${runId}`])

    venueId = randomUUID()
    await db.query(
      `insert into venues (id, owner_account_id, name, address, district, status, created_at)
       values ($1, $2, $3, '1 Đại Cồ Việt, Hai Bà Trưng, Hà Nội', 'Hai Bà Trưng', 'ACTIVE', now())`,
      [venueId, ownerId, venueName],
    )
  } finally {
    await db.end()
  }

  const ownerToken = await login(owner)
  const courtName = 'Sân E2E 1'
  const court = await apiPost<{ id: string }>(ownerToken, '/owner/venue/courts', { name: courtName, sportId })
  await apiPut(ownerToken, `/owner/courts/${court.id}/opening-hours`, {
    openingHours: [1, 2, 3, 4, 5, 6, 7].map((dayOfWeek) => ({
      dayOfWeek,
      openTime: '06:00',
      closeTime: '22:00',
      closed: false,
    })),
  })
  await apiPost(ownerToken, `/owner/courts/${court.id}/price-rules`, {
    kind: 'DEFAULT',
    startTime: '06:00',
    endTime: '22:00',
    pricePerHour: 100_000,
  })

  const seed: Seed = {
    runId,
    venueId,
    venueName,
    courtId: court.id,
    courtName,
    owner,
    member,
    playDate: vietnamDate(3),
  }
  writeFileSync(E2E.seedFile, JSON.stringify(seed, null, 2))
}

async function assertBackendUp() {
  try {
    const response = await fetch(`${E2E.apiUrl}/actuator/health`)
    if (response.ok) return
  } catch {
    // báo lỗi bên dưới
  }
  throw new Error(`Backend chưa chạy ở ${E2E.apiUrl}. Xem cách bật trong frontend/e2e/README.md.`)
}

/** Số di động ngẫu nhiên 09xxxxxxxx: số điện thoại không được trùng giữa các tài khoản. */
function randomPhone() {
  return `09${String(Math.floor(Math.random() * 100_000_000)).padStart(8, '0')}`
}
