import { ApiError } from '@/shared/api'
import { googleLoginErrorMessage, loginErrorMessage } from '../error-messages'

describe('loginErrorMessage', () => {
  it('đổi Retry-After sang số phút', () => {
    const error = new ApiError({
      status: 429,
      code: 'LOGIN_TEMPORARILY_LOCKED',
      message: '',
      retryAfterSeconds: 61,
    })
    expect(loginErrorMessage(error)).toContain('2 phút')
  })

  it('không lộ email có tồn tại hay không', () => {
    const error = new ApiError({ status: 401, code: 'INVALID_CREDENTIALS', message: 'x' })
    expect(loginErrorMessage(error)).toBe('Email hoặc mật khẩu không đúng.')
  })
})

describe('googleLoginErrorMessage', () => {
  it('trả null khi không có lỗi', () => {
    expect(googleLoginErrorMessage(null)).toBeNull()
  })

  it('mã lạ dùng thông báo chung, không in mã ra giao diện', () => {
    expect(googleLoginErrorMessage('<script>')).toBe(googleLoginErrorMessage('OAUTH2_LOGIN_FAILED'))
  })
})
