import type { Uuid } from '@/shared/api'

/** Môn thể thao lấy từ GET /sports (bảng `sports` chỉ có id và tên), không dùng enum cứng. */
export interface Sport {
  id: Uuid
  name: string
}
