import { readFileSync } from 'node:fs'
import type { Account } from './api.ts'
import { E2E } from './env.ts'

/** Dữ liệu global setup tạo cho một lần chạy: một địa điểm, một sân con, một chủ sân, một thành viên. */
export interface Seed {
  runId: string
  venueId: string
  venueName: string
  courtId: string
  courtName: string
  owner: Account
  member: Account
  /** Ngày chơi (giờ Việt Nam), cách hôm nay 3 ngày để luôn qua mốc đặt trước 3 giờ. */
  playDate: string
}

export function loadSeed(): Seed {
  return JSON.parse(readFileSync(E2E.seedFile, 'utf8')) as Seed
}

/** Thời điểm `HH:mm` giờ Việt Nam của ngày chơi, dạng ISO UTC để gửi API. */
export function at(seed: Seed, time: string): string {
  return new Date(`${seed.playDate}T${time}:00+07:00`).toISOString()
}

/** Ngày theo giờ Việt Nam (UTC+7, không có giờ mùa hè), cộng thêm `days` ngày. */
export function vietnamDate(days: number): string {
  return new Date(Date.now() + 7 * 3_600_000 + days * 86_400_000).toISOString().slice(0, 10)
}
