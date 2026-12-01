import type { Uuid } from '@/shared/api'

/** Môn thể thao lấy từ GET /sports (bảng `sports`), không dùng enum cứng. */
export interface Sport {
  id: Uuid
  code: string
  name: string
}
