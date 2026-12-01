import { DOCUMENT_TYPES, IMAGE_TYPES, UPLOAD_MAX_BYTES, validateUploadFile } from '../upload'

describe('validateUploadFile', () => {
  it('nhận ảnh JPEG/PNG/WebP tối đa 5 MB', () => {
    expect(validateUploadFile({ type: 'image/png', size: 1000 }, IMAGE_TYPES)).toBeNull()
    expect(validateUploadFile({ type: 'image/png', size: UPLOAD_MAX_BYTES + 1 }, IMAGE_TYPES)).toBe(
      'FILE_TOO_LARGE',
    )
  })

  it('PDF chỉ nhận ở chế độ tài liệu', () => {
    expect(validateUploadFile({ type: 'application/pdf', size: 1000 }, IMAGE_TYPES)).toBe(
      'UNSUPPORTED_MEDIA_TYPE',
    )
    expect(validateUploadFile({ type: 'application/pdf', size: 1000 }, DOCUMENT_TYPES)).toBeNull()
    expect(validateUploadFile({ type: 'image/gif', size: 1000 }, DOCUMENT_TYPES)).toBe(
      'UNSUPPORTED_MEDIA_TYPE',
    )
  })
})
