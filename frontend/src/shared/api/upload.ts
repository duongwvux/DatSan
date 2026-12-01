import { http } from './http'
import type { Uuid } from './types'

/** Mục đích tệp — backend dùng để quyết định tệp công khai (ảnh) hay riêng tư (giấy tờ, chứng từ). */
export type UploadPurpose =
  | 'AVATAR'
  | 'VENUE_IMAGE'
  | 'REVIEW_IMAGE'
  | 'ANNOUNCEMENT_IMAGE'
  | 'OWNER_DOCUMENT'
  | 'REFUND_PROOF'
  | 'REPORT_EVIDENCE'

export interface UploadedFile {
  id: Uuid
  fileName: string
  contentType: string
  sizeBytes: number
  /** Chỉ tệp công khai (ảnh) mới có URL; giấy tờ riêng tư trả null (use-case-api.md mục 7). */
  url: string | null
}

/** use-case-api.md mục 7: tối đa 5 MiB; ảnh JPEG/PNG/WebP, tài liệu PDF. */
export const UPLOAD_MAX_BYTES = 5 * 1024 * 1024
export const IMAGE_TYPES = ['image/jpeg', 'image/png', 'image/webp'] as const
export const DOCUMENT_TYPES = [...IMAGE_TYPES, 'application/pdf'] as const

export type UploadValidationError = 'FILE_TOO_LARGE' | 'UNSUPPORTED_MEDIA_TYPE' | null

export function validateUploadFile(
  file: { size: number; type: string },
  accept: readonly string[],
): UploadValidationError {
  if (!accept.includes(file.type)) return 'UNSUPPORTED_MEDIA_TYPE'
  if (file.size > UPLOAD_MAX_BYTES) return 'FILE_TOO_LARGE'
  return null
}

export const uploadApi = {
  upload: (file: File, purpose: UploadPurpose, onProgress?: (percent: number) => void) => {
    const form = new FormData()
    form.append('file', file)
    form.append('purpose', purpose)
    return http
      .post<UploadedFile>('/uploads', form, {
        headers: { 'Content-Type': 'multipart/form-data' },
        timeout: 60_000,
        onUploadProgress: (event) => {
          if (onProgress && event.total) onProgress(Math.round((event.loaded / event.total) * 100))
        },
      })
      .then((res) => res.data)
  },
}
