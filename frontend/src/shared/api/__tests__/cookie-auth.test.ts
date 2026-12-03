import { http, HttpResponse } from 'msw'
import { setupServer } from 'msw/node'
import { accessTokenStore } from '../access-token'
import { ApiError } from '../api-error'
import { cookieAuthPost, refreshAccessToken } from '../cookie-auth'

const api = (path: string) => `*/api/v1${path}`
const tokenBody = { accessToken: 'new-access', tokenType: 'Bearer', expiresIn: 900 }
const csrfRejected = () =>
  HttpResponse.json(
    { code: 'CSRF_INVALID', message: 'Thiếu hoặc sai CSRF token.', timestamp: '', errors: [] },
    { status: 403 },
  )

const server = setupServer()
const csrfHeadersSeen: (string | null)[] = []

beforeAll(() => server.listen({ onUnhandledFrame: 'error' }))
afterEach(() => {
  server.resetHandlers()
  csrfHeadersSeen.length = 0
  accessTokenStore.revoke()
  document.cookie = 'XSRF-TOKEN=; max-age=0; path=/'
})
afterAll(() => server.close())

describe('cookieAuthPost', () => {
  it('không có cookie XSRF-TOKEN thì lấy token qua GET /auth/csrf rồi gửi header', async () => {
    server.use(
      http.get(api('/auth/csrf'), () =>
        HttpResponse.json({ headerName: 'X-XSRF-TOKEN', token: 'from-endpoint' }),
      ),
      http.post(api('/auth/logout'), ({ request }) => {
        csrfHeadersSeen.push(request.headers.get('X-XSRF-TOKEN'))
        return new HttpResponse(null, { status: 204 })
      }),
    )

    await cookieAuthPost('/auth/logout')
    expect(csrfHeadersSeen).toEqual(['from-endpoint'])
  })

  it('ưu tiên cookie XSRF-TOKEN', async () => {
    document.cookie = 'XSRF-TOKEN=from-cookie; path=/'
    server.use(
      http.post(api('/auth/logout'), ({ request }) => {
        csrfHeadersSeen.push(request.headers.get('X-XSRF-TOKEN'))
        return new HttpResponse(null, { status: 204 })
      }),
    )

    await cookieAuthPost('/auth/logout')
    expect(csrfHeadersSeen).toEqual(['from-cookie'])
  })

  it('bị từ chối CSRF thì lấy token mới và thử lại đúng một lần', async () => {
    document.cookie = 'XSRF-TOKEN=stale; path=/'
    server.use(
      http.get(api('/auth/csrf'), () => HttpResponse.json({ headerName: 'X-XSRF-TOKEN', token: 'fresh' })),
      http.post(api('/auth/logout'), ({ request }) => {
        const header = request.headers.get('X-XSRF-TOKEN')
        csrfHeadersSeen.push(header)
        return header === 'fresh' ? new HttpResponse(null, { status: 204 }) : csrfRejected()
      }),
    )

    await cookieAuthPost('/auth/logout')
    expect(csrfHeadersSeen).toEqual(['stale', 'fresh'])
  })
})

describe('refreshAccessToken', () => {
  beforeEach(() => {
    document.cookie = 'XSRF-TOKEN=csrf; path=/'
  })

  it('lưu access token mới khi thành công', async () => {
    server.use(http.post(api('/auth/refresh'), () => HttpResponse.json(tokenBody)))

    await expect(refreshAccessToken()).resolves.toBe('new-access')
    expect(accessTokenStore.get()).toBe('new-access')
  })

  it('gộp các lời gọi đồng thời thành một request', async () => {
    let calls = 0
    server.use(
      http.post(api('/auth/refresh'), () => {
        calls += 1
        return HttpResponse.json(tokenBody)
      }),
    )

    const results = await Promise.all([refreshAccessToken(), refreshAccessToken(), refreshAccessToken()])
    expect(results).toEqual(['new-access', 'new-access', 'new-access'])
    expect(calls).toBe(1)
  })

  it('trả null khi phiên không còn (401)', async () => {
    accessTokenStore.set('old')
    server.use(
      http.post(api('/auth/refresh'), () =>
        HttpResponse.json({ code: 'INVALID_TOKEN', message: '', timestamp: '', errors: [] }, { status: 401 }),
      ),
    )

    await expect(refreshAccessToken()).resolves.toBeNull()
    expect(accessTokenStore.get()).toBeNull()
  })

  it('ném ApiError khi lỗi tạm thời (5xx), không coi là đã đăng xuất', async () => {
    accessTokenStore.set('old')
    server.use(
      http.post(api('/auth/refresh'), () =>
        HttpResponse.json(
          { code: 'INTERNAL_ERROR', message: 'Lỗi', timestamp: '', errors: [] },
          { status: 503 },
        ),
      ),
    )

    await expect(refreshAccessToken()).rejects.toBeInstanceOf(ApiError)
    expect(accessTokenStore.get()).toBe('old')
  })

  it('bỏ kết quả nếu người dùng đăng xuất trong lúc refresh', async () => {
    let release: (() => void) | null = null
    server.use(
      http.post(api('/auth/refresh'), async () => {
        await new Promise<void>((resolve) => (release = resolve))
        return HttpResponse.json(tokenBody)
      }),
    )

    const pending = refreshAccessToken()
    await vi.waitFor(() => expect(release).not.toBeNull())
    accessTokenStore.revoke()
    release!()

    await expect(pending).resolves.toBeNull()
    expect(accessTokenStore.get()).toBeNull()
  })
})
