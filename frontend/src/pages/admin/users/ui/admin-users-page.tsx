import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Search, Users } from 'lucide-react'
import { useState } from 'react'
import { toast } from 'sonner'
import { adminUserApi, adminUserQueries, type AdminUser } from '@/entities/user'
import { errorMessage } from '@/shared/api'
import { formatDateTime, useDebouncedValue } from '@/shared/lib'
import {
  Badge,
  Button,
  ConfirmDialog,
  EmptyState,
  ErrorState,
  FormField,
  Input,
  PageHeader,
  Pagination,
  Skeleton,
  Textarea,
} from '@/shared/ui'

const ROLE_LABEL = { MEMBER: 'Thành viên', OWNER: 'Chủ sân', ADMIN: 'Quản trị' } as const

/** UC-18 — người dùng: tìm kiếm, phân trang, khóa / mở khóa kèm lý do. */
export function AdminUsersPage() {
  const queryClient = useQueryClient()
  const [q, setQ] = useState('')
  const [page, setPage] = useState(0)
  const query = useDebouncedValue(q.trim())
  const [target, setTarget] = useState<{ user: AdminUser; action: 'lock' | 'unlock' } | null>(null)
  const [reason, setReason] = useState('')
  const { data, isPending, isError, refetch } = useQuery({
    ...adminUserQueries.list({ q: query || undefined, page, size: 10 }),
    placeholderData: keepPreviousData,
  })

  const mutate = useMutation({
    mutationFn: async () => {
      if (target!.action === 'lock') await adminUserApi.lock(target!.user.id, reason.trim())
      else await adminUserApi.unlock(target!.user.id)
    },
    onSuccess: () => {
      toast.success(
        target!.action === 'lock'
          ? 'Đã khóa tài khoản. Mọi phiên đăng nhập bị thu hồi.'
          : 'Đã mở khóa tài khoản.',
      )
      setTarget(null)
      setReason('')
      void queryClient.invalidateQueries({ queryKey: adminUserQueries.all() })
    },
    onError: (error) => toast.error(errorMessage(error)),
  })

  return (
    <div className="max-w-5xl space-y-6">
      <PageHeader title="Người dùng" />
      <label className="relative block max-w-md">
        <span className="sr-only">Tìm người dùng</span>
        <Search className="absolute top-1/2 left-3 size-4 -translate-y-1/2 text-muted-foreground" />
        <Input
          className="pl-9"
          placeholder="Tên, email, mã tài khoản, số điện thoại"
          value={q}
          onChange={(event) => {
            setQ(event.target.value)
            setPage(0)
          }}
        />
      </label>
      {isError ? (
        <ErrorState onRetry={() => void refetch()} />
      ) : isPending ? (
        <Skeleton className="h-60 w-full" />
      ) : data.items.length === 0 ? (
        <EmptyState icon={Users} title="Không tìm thấy người dùng" />
      ) : (
        <>
          <ul className="space-y-2">
            {data.items.map((user) => (
              <li
                key={user.id}
                className="flex flex-col gap-3 rounded-md border bg-card p-4 sm:flex-row sm:items-center"
              >
                <div className="min-w-0 flex-1 space-y-1">
                  <p className="flex flex-wrap items-center gap-2 font-semibold">
                    {user.fullName}
                    <span className="text-sm font-normal text-muted-foreground tabular">
                      {user.accountCode}
                    </span>
                    {user.roles.map((role) => (
                      <Badge key={role} variant="secondary">
                        {ROLE_LABEL[role]}
                      </Badge>
                    ))}
                    {user.status === 'LOCKED' && (
                      <Badge
                        variant="outline"
                        className="border-destructive/30 bg-destructive/10 text-destructive"
                      >
                        Đã khóa
                      </Badge>
                    )}
                  </p>
                  <p className="truncate text-sm text-muted-foreground">
                    {user.email}
                    {user.phone && ` · ${user.phone}`} · tạo {formatDateTime(user.createdAt)}
                  </p>
                  {user.lockReason && (
                    <p className="text-sm text-destructive">Lý do khóa: {user.lockReason}</p>
                  )}
                </div>
                {user.status === 'LOCKED' ? (
                  <Button size="sm" variant="outline" onClick={() => setTarget({ user, action: 'unlock' })}>
                    Mở khóa
                  </Button>
                ) : (
                  <Button size="sm" variant="outline" onClick={() => setTarget({ user, action: 'lock' })}>
                    Khóa
                  </Button>
                )}
              </li>
            ))}
          </ul>
          <Pagination page={data.page} totalPages={data.totalPages} onChange={setPage} />
        </>
      )}
      <ConfirmDialog
        open={!!target}
        onOpenChange={(open) => !open && setTarget(null)}
        title={
          target?.action === 'lock'
            ? `Khóa ${target.user.fullName}?`
            : `Mở khóa ${target?.user.fullName ?? ''}?`
        }
        description={
          target?.action === 'lock'
            ? 'Tài khoản mất toàn bộ phiên đăng nhập. Đơn và hoàn tiền đang có không bị hủy tự động.'
            : 'Người dùng đăng nhập lại được.'
        }
        confirmLabel={target?.action === 'lock' ? 'Khóa tài khoản' : 'Mở khóa'}
        destructive={target?.action === 'lock'}
        pending={mutate.isPending}
        confirmDisabled={target?.action === 'lock' && !reason.trim()}
        onConfirm={() => mutate.mutate()}
      >
        {target?.action === 'lock' && (
          <FormField label="Lý do" htmlFor="lock-reason" required>
            <Textarea
              id="lock-reason"
              rows={3}
              maxLength={500}
              value={reason}
              onChange={(event) => setReason(event.target.value)}
            />
          </FormField>
        )}
      </ConfirmDialog>
    </div>
  )
}
