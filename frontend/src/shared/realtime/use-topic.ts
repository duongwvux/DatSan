import { useEffect, useLayoutEffect, useRef } from 'react'
import { onRealtimeReconnect, subscribeTopic } from './stomp-client'

/**
 * Đăng ký một topic trong vòng đời component. `onReconnect` chạy khi kết nối được khôi phục
 * (thường là invalidate query để tải lại qua REST). Truyền `destination = null` để tạm tắt.
 */
export function useTopic<T>(
  destination: string | null,
  onMessage: (payload: T) => void,
  onReconnect?: () => void,
) {
  const messageRef = useRef(onMessage)
  const reconnectRef = useRef(onReconnect)
  useLayoutEffect(() => {
    messageRef.current = onMessage
    reconnectRef.current = onReconnect
  })

  useEffect(() => {
    if (!destination) return
    const unsubscribe = subscribeTopic<T>(destination, (payload) => messageRef.current(payload))
    const offReconnect = onRealtimeReconnect(() => reconnectRef.current?.())
    return () => {
      unsubscribe()
      offReconnect()
    }
  }, [destination])
}
