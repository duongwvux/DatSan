import { Client, type StompSubscription } from '@stomp/stompjs'
import { accessTokenStore } from '@/shared/api'
import { env } from '@/shared/config'

/**
 * Một kết nối STOMP dùng chung cho cả app (TV2 sở hữu hạ tầng realtime phía backend).
 * Quy ước use-case-api.md mục 5.2: sau reconnect phải tải lại dữ liệu qua REST vì có thể đã lỡ sự kiện.
 *
 * Khi bật mock (MSW không giả lập được WebSocket), các topic đi qua một bus trong bộ nhớ:
 * mock handler gọi `publishLocal()` để đẩy sự kiện như backend thật.
 */

interface Entry {
  destination: string
  onMessage: (body: string) => void
  subscription: StompSubscription | null
}

const entries = new Set<Entry>()
const reconnectListeners = new Set<() => void>()
let hasConnectedBefore = false

function resolveWsUrl(path: string) {
  if (/^wss?:\/\//.test(path)) return path
  const protocol = window.location.protocol === 'https:' ? 'wss' : 'ws'
  return `${protocol}://${window.location.host}${path}`
}

let client: Client | null = null

function getClient() {
  if (client) return client
  const instance = new Client({
    brokerURL: resolveWsUrl(env.wsUrl),
    reconnectDelay: 3_000,
    heartbeatIncoming: 10_000,
    heartbeatOutgoing: 10_000,
    beforeConnect: async () => {
      const token = accessTokenStore.get()
      instance.connectHeaders = token ? { Authorization: `Bearer ${token}` } : {}
    },
    onConnect: () => {
      entries.forEach((entry) => {
        entry.subscription = instance.subscribe(entry.destination, (message) => entry.onMessage(message.body))
      })
      if (hasConnectedBefore) reconnectListeners.forEach((listener) => listener())
      hasConnectedBefore = true
    },
  })
  client = instance
  return instance
}

/* ---------- Bus cục bộ cho chế độ mock ---------- */

const localListeners = new Map<string, Set<(body: string) => void>>()

/** Chỉ dùng trong mock: phát sự kiện tới các subscriber của `destination`. */
export function publishLocal(destination: string, payload: unknown) {
  const body = JSON.stringify(payload)
  localListeners.get(destination)?.forEach((listener) => listener(body))
}

function subscribeLocal(destination: string, onMessage: (body: string) => void) {
  const set = localListeners.get(destination) ?? new Set()
  set.add(onMessage)
  localListeners.set(destination, set)
  return () => {
    set.delete(onMessage)
  }
}

/** Đăng ký topic; tự kết nối khi có subscriber đầu tiên, tự ngắt khi không còn ai. */
export function subscribeTopic<T>(destination: string, onMessage: (payload: T) => void) {
  if (env.enableMocks) {
    return subscribeLocal(destination, (body) => onMessage(JSON.parse(body) as T))
  }

  const stomp = getClient()
  const entry: Entry = {
    destination,
    onMessage: (body) => onMessage(JSON.parse(body) as T),
    subscription: null,
  }
  entries.add(entry)

  if (stomp.connected) {
    entry.subscription = stomp.subscribe(destination, (message) => entry.onMessage(message.body))
  } else if (!stomp.active) {
    stomp.activate()
  }

  return () => {
    entry.subscription?.unsubscribe()
    entries.delete(entry)
    if (entries.size === 0) {
      hasConnectedBefore = false
      void stomp.deactivate()
    }
  }
}

/** Gọi lại khi kết nối được khôi phục, dùng để invalidate query liên quan. */
export function onRealtimeReconnect(listener: () => void) {
  reconnectListeners.add(listener)
  return () => {
    reconnectListeners.delete(listener)
  }
}
