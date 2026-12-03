import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { setupServer } from 'msw/node'
import { useSessionStore } from '@/entities/session'
import { ChangePasswordForm } from '../change-password-form'

const server = setupServer()
beforeAll(() => server.listen({ onUnhandledFrame: 'error' }))
afterEach(() => server.resetHandlers())
afterAll(() => server.close())

function renderForm(onSuccess = vi.fn()) {
  const client = new QueryClient({ defaultOptions: { mutations: { retry: false } } })
  render(
    <QueryClientProvider client={client}>
      <ChangePasswordForm onSuccess={onSuccess} />
    </QueryClientProvider>,
  )
  return onSuccess
}

async function fill(current: string, next: string, confirm = next) {
  const user = userEvent.setup()
  await user.type(screen.getByLabelText('Mật khẩu hiện tại'), current)
  await user.type(screen.getByLabelText('Mật khẩu mới'), next)
  await user.type(screen.getByLabelText('Nhập lại mật khẩu mới'), confirm)
  await user.click(screen.getByRole('button', { name: 'Đổi mật khẩu' }))
}

describe('ChangePasswordForm', () => {
  it('hiện lỗi của backend dưới ô mật khẩu hiện tại', async () => {
    server.use(
      http.post('*/api/v1/users/me/password-changes', () =>
        HttpResponse.json(
          {
            code: 'VALIDATION_FAILED',
            message: 'Dữ liệu không hợp lệ.',
            timestamp: '',
            errors: [
              { field: 'currentPassword', code: 'INVALID_VALUE', message: 'Mật khẩu hiện tại không đúng.' },
            ],
          },
          { status: 400 },
        ),
      ),
    )
    renderForm()
    await fill('notright1', 'newpass123')
    expect(await screen.findByText('Mật khẩu hiện tại không đúng.')).toBeTruthy()
  })

  it('thành công thì xóa phiên phía client và gọi onSuccess', async () => {
    server.use(http.post('*/api/v1/users/me/password-changes', () => new HttpResponse(null, { status: 204 })))
    useSessionStore.setState({
      status: 'authenticated',
      user: {
        id: '1',
        accountCode: 'TK000001',
        fullName: 'A',
        email: 'a@b.vn',
        emailVerified: true,
        phone: null,
        avatarUrl: null,
        roles: ['MEMBER'],
      },
    })
    const onSuccess = renderForm()
    await fill('password', 'newpass123')
    await vi.waitFor(() => expect(onSuccess).toHaveBeenCalled())
    expect(useSessionStore.getState().status).toBe('anonymous')
  })

  it('báo lỗi khi nhập lại không khớp', async () => {
    renderForm()
    await fill('password', 'newpass123', 'other1234')
    expect(await screen.findByText('Mật khẩu nhập lại không khớp')).toBeTruthy()
  })
})
