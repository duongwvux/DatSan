import { registerSchema } from '../register-schema'

const valid = {
  fullName: 'Nguyễn Văn A',
  gender: 'MALE',
  dateOfBirth: '2000-01-01',
  contactAddress: 'Cầu Giấy, Hà Nội',
  email: 'a@datsan.vn',
  phone: '0912345678',
  password: 'matkhau123',
  confirmPassword: 'matkhau123',
}

const issues = (values: object) =>
  registerSchema.safeParse(values).error?.issues.map((issue) => issue.path.join('.')) ?? []

describe('registerSchema (Q03)', () => {
  it('chấp nhận dữ liệu hợp lệ, cả số +84', () => {
    expect(registerSchema.safeParse(valid).success).toBe(true)
    expect(registerSchema.safeParse({ ...valid, phone: '+84912345678' }).success).toBe(true)
  })

  it('mật khẩu tối thiểu 8 ký tự và phải nhập lại khớp', () => {
    expect(issues({ ...valid, password: '1234567', confirmPassword: '1234567' })).toContain('password')
    expect(issues({ ...valid, confirmPassword: 'khac123456' })).toContain('confirmPassword')
  })

  it('mật khẩu tối đa 72 byte UTF-8', () => {
    const long = 'đ'.repeat(37) // 74 byte
    expect(issues({ ...valid, password: long, confirmPassword: long })).toContain('password')
  })

  it('báo lỗi đúng trường cho email, SĐT, họ tên, giới tính', () => {
    expect(issues({ ...valid, email: 'abc' })).toContain('email')
    expect(issues({ ...valid, phone: '12345' })).toContain('phone')
    expect(issues({ ...valid, fullName: 'A' })).toContain('fullName')
    expect(issues({ ...valid, gender: '' })).toContain('gender')
  })

  it('ngày sinh không được ở tương lai', () => {
    expect(issues({ ...valid, dateOfBirth: '2999-01-01' })).toContain('dateOfBirth')
  })
})
