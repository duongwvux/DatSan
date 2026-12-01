import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Bell } from 'lucide-react'
import { useNavigate } from 'react-router'
import { toast } from 'sonner'
import { notificationApi, notificationQueries, type AppNotification } from '@/entities/notification'
import { useTopic } from '@/shared/realtime'
import { cn, formatRelative } from '@/shared/lib'
import {
  Button,
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuLabel,
  DropdownMenuSeparator,
  DropdownMenuTrigger,
  Spinner,
} from '@/shared/ui'

/** Chuông thông báo trong app: số chưa đọc, danh sách, đánh dấu đã đọc, cập nhật realtime. */
export function NotificationBell({ className }: { className?: string }) {
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const { data, isPending, isError } = useQuery(notificationQueries.list())
  const refresh = () => void queryClient.invalidateQueries({ queryKey: notificationQueries.all() })

  useTopic<{ notification: AppNotification }>(
    '/user/queue/notifications',
    (event) => {
      refresh()
      if (event.notification) toast(event.notification.title, { description: event.notification.body })
    },
    refresh,
  )

  const markRead = useMutation({
    mutationFn: notificationApi.markRead,
    onSuccess: refresh,
  })

  const open = (item: AppNotification) => {
    if (!item.read) markRead.mutate(item.id)
    if (item.link) navigate(item.link)
  }

  const unread = data?.unreadCount ?? 0

  return (
    <DropdownMenu>
      <DropdownMenuTrigger asChild>
        <Button
          variant="ghost"
          size="icon"
          className={cn('relative', className)}
          aria-label={unread ? `Thông báo, ${unread} chưa đọc` : 'Thông báo'}
        >
          <Bell className="size-5" />
          {unread > 0 && (
            <span className="absolute top-1 right-1 grid min-w-4 place-items-center rounded-full bg-destructive px-1 text-[0.625rem] leading-4 font-semibold text-white tabular">
              {unread > 9 ? '9+' : unread}
            </span>
          )}
        </Button>
      </DropdownMenuTrigger>
      <DropdownMenuContent align="end" className="w-[min(22rem,calc(100vw-2rem))] p-0">
        <DropdownMenuLabel className="px-3 py-2.5">Thông báo</DropdownMenuLabel>
        <DropdownMenuSeparator className="m-0" />
        <div className="max-h-96 overflow-y-auto">
          {isPending ? (
            <div className="grid place-items-center py-8">
              <Spinner />
            </div>
          ) : isError ? (
            <p className="px-3 py-6 text-center text-sm text-muted-foreground">Không tải được thông báo.</p>
          ) : data.items.length === 0 ? (
            <p className="px-3 py-6 text-center text-sm text-muted-foreground">Chưa có thông báo nào.</p>
          ) : (
            data.items.map((item) => (
              <DropdownMenuItem
                key={item.id}
                onSelect={() => open(item)}
                className="flex flex-col items-start gap-0.5 rounded-none border-b px-3 py-2.5 last:border-b-0"
              >
                <span className="flex w-full items-start gap-2">
                  {!item.read && (
                    <span
                      aria-label="Chưa đọc"
                      className="mt-1.5 size-2 shrink-0 rounded-full bg-court-green"
                    />
                  )}
                  <span className={cn('flex-1 text-sm', !item.read && 'font-semibold')}>{item.title}</span>
                </span>
                <span className="line-clamp-2 text-xs text-muted-foreground">{item.body}</span>
                <span className="text-xs text-muted-foreground">{formatRelative(item.createdAt)}</span>
              </DropdownMenuItem>
            ))
          )}
        </div>
      </DropdownMenuContent>
    </DropdownMenu>
  )
}
