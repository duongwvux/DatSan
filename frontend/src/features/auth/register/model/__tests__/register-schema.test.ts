import { registerSchema } from '../register-schema'

const base = {
  fullName: 'Nguyễn Văn A',
  gender: 'MALE',
  dateOfBirth: '2000-01-01',
  contactAddress: 'Cầu Giấy, Hà Nội',
  email: 'a@datsan.vn',
  phone: '0912345678',
  password: 'secret123',
  confirmPassword: 'secret123',
}

const issues = (values: object) =>
  registerSchema.safeParse(values).error?.issues.map((issue) => issue.path.join('.')) ?? []

describe('registerSchema (Q03)', () => {
  it('hợp lệ với dữ liệu chuẩn', () => {
    expect(registerSchema.safeParse(base).success).toBe(true)
  })

  it.each(['0912 345 678', '+84912345678', '84912345678', '091.234.5678'])('chấp nhận số %s', (phone) => {
    expect(registerSchema.safeParse({ ...base, phone }).success).toBe(true)
  })

  it.each(['091234567', '12345678901', 'abc'])('từ chối số %s', (phone) => {
    expect(registerSchema.safeParse({ ...base, phone }).success).toBe(false)
  })

  it('báo lỗi ở confirmPassword khi không khớp', () => {
    const result = registerSchema.safeParse({ ...base, confirmPassword: 'other1234' })
    expect(result.success).toBe(false)
    expect(result.error?.issues[0]?.path).toEqual(['confirmPassword'])
  })

  it('mật khẩu tối đa 72 byte UTF-8', () => {
    const long = 'đ'.repeat(37) // 74 byte
    expect(issues({ ...base, password: long, confirmPassword: long })).toContain('password')
  })

  it('báo lỗi đúng trường cho họ tên, giới tính, địa chỉ', () => {
    expect(issues({ ...base, fullName: 'A' })).toContain('fullName')
    expect(issues({ ...base, gender: '' })).toContain('gender')
    expect(issues({ ...base, contactAddress: '  ' })).toContain('contactAddress')
  })

  it('ngày sinh không được ở tương lai', () => {
    expect(issues({ ...base, dateOfBirth: '2999-01-01' })).toContain('dateOfBirth')
  })
})
