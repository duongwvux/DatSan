/**
 * Đồng bộ trạng thái đăng nhập giữa các tab cùng trình duyệt.
 * Cookie refresh dùng chung cho mọi tab, nhưng access token và User nằm trong bộ nhớ từng tab,
 * nên đăng nhập/đăng xuất ở một tab phải báo cho các tab còn lại.
 */
export type SessionSyncEvent = 'login' | 'logout'

const CHANNEL = 'datsan:session'

/**
 * Một channel duy nhất cho cả gửi và nhận trong tab. BroadcastChannel giao tin cho mọi instance
 * khác cùng tên, kể cả instance khác trong chính tab này; chỉ instance đã gửi là không nhận.
 * Nếu gửi bằng một instance riêng, tab vừa đăng nhập sẽ tự nhận 'login' và refresh thêm một lần.
 */
let channel: BroadcastChannel | null | undefined

function getChannel(): BroadcastChannel | null {
  if (channel === undefined) {
    channel = typeof BroadcastChannel === 'undefined' ? null : new BroadcastChannel(CHANNEL)
  }
  return channel
}

export function broadcastSession(event: SessionSyncEvent) {
  getChannel()?.postMessage(event)
}

/** Nhận sự kiện từ tab khác (không nhận sự kiện do chính tab này phát). */
export function subscribeSession(listener: (event: SessionSyncEvent) => void): () => void {
  const current = getChannel()
  if (!current) return () => {}
  const onMessage = (message: MessageEvent<unknown>) => {
    if (message.data === 'login' || message.data === 'logout') listener(message.data)
  }
  current.addEventListener('message', onMessage)
  return () => current.removeEventListener('message', onMessage)
}
