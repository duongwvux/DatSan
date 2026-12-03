import { broadcastSession, subscribeSession } from '../session-sync'

const flush = () => new Promise((resolve) => setTimeout(resolve, 20))

describe('session-sync', () => {
  it('không nhận lại sự kiện do chính tab này phát', async () => {
    const listener = vi.fn()
    const unsubscribe = subscribeSession(listener)

    broadcastSession('login')
    await flush()

    expect(listener).not.toHaveBeenCalled()
    unsubscribe()
  })

  it('nhận sự kiện từ tab khác và bỏ dữ liệu lạ', async () => {
    const listener = vi.fn()
    const unsubscribe = subscribeSession(listener)
    const otherTab = new BroadcastChannel('datsan:session')

    otherTab.postMessage('logout')
    otherTab.postMessage('something-else')
    await flush()

    expect(listener).toHaveBeenCalledTimes(1)
    expect(listener).toHaveBeenCalledWith('logout')
    otherTab.close()
    unsubscribe()
  })

  it('hủy đăng ký thì không nhận nữa', async () => {
    const listener = vi.fn()
    subscribeSession(listener)()
    const otherTab = new BroadcastChannel('datsan:session')

    otherTab.postMessage('login')
    await flush()

    expect(listener).not.toHaveBeenCalled()
    otherTab.close()
  })
})
