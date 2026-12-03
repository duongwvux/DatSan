import type { FieldValues, Path, UseFormSetError } from 'react-hook-form'
import { ApiError } from '@/shared/api'

/**
 * Gắn lỗi theo field từ `VALIDATION_FAILED` của backend vào form. Field không có trong form
 * thì gom vào lỗi chung (`root`). Trả `true` nếu đã xử lý được lỗi.
 */
export function applyServerFieldErrors<T extends FieldValues>(
  error: unknown,
  setError: UseFormSetError<T>,
  fields: readonly Path<T>[],
): boolean {
  if (!(error instanceof ApiError) || error.fieldErrors.length === 0) return false

  const unknown: string[] = []
  for (const fieldError of error.fieldErrors) {
    const field = fields.find((name) => name === fieldError.field)
    if (field) setError(field, { type: 'server', message: fieldError.message })
    else unknown.push(fieldError.message)
  }
  if (unknown.length > 0) setError('root', { type: 'server', message: unknown.join(' ') })
  return true
}
