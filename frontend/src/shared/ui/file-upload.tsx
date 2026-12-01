import { FileText, Loader2, Upload, X } from 'lucide-react'
import { useId, useRef, useState } from 'react'
import {
  DOCUMENT_TYPES,
  IMAGE_TYPES,
  UPLOAD_MAX_BYTES,
  errorMessage,
  uploadApi,
  validateUploadFile,
  type UploadPurpose,
  type UploadedFile,
} from '@/shared/api'
import { cn } from '@/shared/lib/cn'
import { Button } from './button'

const VALIDATION_MESSAGE = {
  FILE_TOO_LARGE: `Tệp vượt quá ${UPLOAD_MAX_BYTES / 1024 / 1024} MB.`,
  UNSUPPORTED_MEDIA_TYPE: 'Định dạng không hỗ trợ.',
} as const

function formatSize(bytes: number) {
  return bytes >= 1024 * 1024 ? `${(bytes / 1024 / 1024).toFixed(1)} MB` : `${Math.ceil(bytes / 1024)} KB`
}

/**
 * Tải tệp lên `POST /uploads`: kiểm tra loại và dung lượng phía client, hiện tiến trình.
 * `kind = 'image'` nhận JPEG/PNG/WebP; `kind = 'document'` nhận thêm PDF.
 * Component chỉ quản lý tệp đang tải; danh sách tệp đã tải do nơi dùng giữ (`value`).
 */
export function FileUpload({
  purpose,
  kind = 'image',
  value,
  onChange,
  maxFiles = 1,
  label = 'Chọn tệp',
  className,
  invalid,
}: {
  purpose: UploadPurpose
  kind?: 'image' | 'document'
  value: UploadedFile[]
  onChange: (files: UploadedFile[]) => void
  maxFiles?: number
  label?: string
  className?: string
  invalid?: boolean
}) {
  const inputId = useId()
  const inputRef = useRef<HTMLInputElement>(null)
  const [progress, setProgress] = useState<number | null>(null)
  const [error, setError] = useState<string | null>(null)
  const accept = kind === 'image' ? IMAGE_TYPES : DOCUMENT_TYPES
  const full = value.length >= maxFiles

  const handleFile = async (file: File | undefined) => {
    if (!file) return
    setError(null)
    const invalidReason = validateUploadFile(file, accept)
    if (invalidReason) {
      setError(VALIDATION_MESSAGE[invalidReason])
      return
    }
    setProgress(0)
    try {
      const uploaded = await uploadApi.upload(file, purpose, setProgress)
      onChange(maxFiles === 1 ? [uploaded] : [...value, uploaded])
    } catch (uploadError) {
      setError(errorMessage(uploadError, 'Tải tệp lên không thành công.'))
    } finally {
      setProgress(null)
      if (inputRef.current) inputRef.current.value = ''
    }
  }

  return (
    <div className={cn('space-y-2', className)}>
      {value.length > 0 && (
        <ul className="space-y-1.5">
          {value.map((file) => (
            <li key={file.id} className="flex items-center gap-3 rounded-md border bg-card p-2 text-sm">
              {file.url && file.contentType.startsWith('image/') ? (
                <img src={file.url} alt="" className="size-10 shrink-0 rounded object-cover" />
              ) : (
                <FileText className="size-5 shrink-0 text-muted-foreground" />
              )}
              <span className="min-w-0 flex-1 truncate">{file.fileName}</span>
              <span className="shrink-0 text-muted-foreground tabular">{formatSize(file.sizeBytes)}</span>
              <Button
                type="button"
                variant="ghost"
                size="icon-sm"
                aria-label={`Bỏ ${file.fileName}`}
                onClick={() => onChange(value.filter((item) => item.id !== file.id))}
              >
                <X />
              </Button>
            </li>
          ))}
        </ul>
      )}

      {(!full || maxFiles === 1) && (
        <label
          htmlFor={inputId}
          className={cn(
            'flex cursor-pointer items-center gap-3 rounded-md border border-dashed px-3 py-3 text-sm transition-colors hover:bg-accent',
            invalid && 'border-destructive',
            progress !== null && 'pointer-events-none opacity-70',
          )}
        >
          {progress !== null ? (
            <Loader2 className="size-5 animate-spin text-muted-foreground" />
          ) : (
            <Upload className="size-5 text-muted-foreground" />
          )}
          <span className="flex-1">
            {progress !== null ? `Đang tải lên… ${progress}%` : full ? 'Thay tệp khác' : label}
            <span className="block text-xs text-muted-foreground">
              {kind === 'image' ? 'JPEG, PNG, WebP' : 'JPEG, PNG, WebP hoặc PDF'}, tối đa 5 MB
            </span>
          </span>
          <input
            ref={inputRef}
            id={inputId}
            type="file"
            accept={accept.join(',')}
            className="sr-only"
            disabled={progress !== null}
            onChange={(event) => void handleFile(event.target.files?.[0])}
          />
        </label>
      )}

      {progress !== null && (
        <div className="h-1.5 overflow-clip rounded-full bg-muted" aria-hidden>
          <div className="h-full bg-court-green transition-[width]" style={{ width: `${progress}%` }} />
        </div>
      )}
      {error && <p className="text-sm text-destructive">{error}</p>}
    </div>
  )
}
