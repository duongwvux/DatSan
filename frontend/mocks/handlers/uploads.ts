import { delay, http, HttpResponse } from 'msw'
import type { UploadedFile } from '@/shared/api'
import { db, uid } from '../db'
import { api, error, guarded } from '../utils'

const PUBLIC_PURPOSES = ['AVATAR', 'VENUE_IMAGE', 'REVIEW_IMAGE', 'ANNOUNCEMENT_IMAGE']
const ALLOWED = ['image/jpeg', 'image/png', 'image/webp', 'application/pdf']

function readAsDataUrl(file: File) {
  return new Promise<string>((resolve, reject) => {
    const reader = new FileReader()
    reader.onload = () => resolve(String(reader.result))
    reader.onerror = () => reject(reader.error)
    reader.readAsDataURL(file)
  })
}

export const uploadHandlers = [
  http.post(
    api('/uploads'),
    guarded('MEMBER', async ({ request, user }) => {
      const form = await request.formData()
      const file = form.get('file')
      const purpose = String(form.get('purpose') ?? '')
      if (!(file instanceof File)) return error(400, 'VALIDATION_FAILED', 'Thiếu tệp.')
      if (!ALLOWED.includes(file.type))
        return error(415, 'UNSUPPORTED_MEDIA_TYPE', 'Định dạng tệp không hỗ trợ.')
      if (file.size > 5 * 1024 * 1024) return error(413, 'FILE_TOO_LARGE', 'Tệp vượt quá 5 MB.')
      await delay(600)
      // Ảnh nhỏ lưu dạng data URL để còn hiển thị sau khi tải lại trang.
      const url = file.size < 400 * 1024 ? await readAsDataUrl(file) : URL.createObjectURL(file)
      const isPublic = PUBLIC_PURPOSES.includes(purpose)
      const upload = {
        id: uid(),
        ownerId: user.id,
        fileName: file.name,
        contentType: file.type,
        sizeBytes: file.size,
        url,
        isPublic,
      }
      db.uploads.push(upload)
      const body: UploadedFile = {
        id: upload.id,
        fileName: upload.fileName,
        contentType: upload.contentType,
        sizeBytes: upload.sizeBytes,
        url: isPublic ? url : null,
      }
      return HttpResponse.json(body, { status: 201 })
    }),
  ),
]
