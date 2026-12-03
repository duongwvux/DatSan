import { newPasswordSchema } from '../password'

const valid = (value: string) => newPasswordSchema.safeParse(value).success

describe('newPasswordSchema (khớp PasswordPolicy ở backend)', () => {
  it('cần ít nhất 8 ký tự', () => {
    expect(valid('1234567')).toBe(false)
    expect(valid('12345678')).toBe(true)
  })

  it('đếm theo ký tự, không theo byte', () => {
    // 8 ký tự có dấu: 8 ký tự nhưng hơn 8 byte.
    expect(valid('mậtkhẩuu')).toBe(true)
    expect(valid('🏸🏸🏸🏸🏸🏸🏸')).toBe(false)
  })

  it('tối đa 72 byte UTF-8', () => {
    expect(valid('a'.repeat(72))).toBe(true)
    expect(valid('a'.repeat(73))).toBe(false)
    // 25 ký tự "ẩ" (3 byte mỗi ký tự) = 75 byte.
    expect(valid('ẩ'.repeat(25))).toBe(false)
  })

  it('không trim khoảng trắng', () => {
    expect(newPasswordSchema.parse(' secret12 ')).toBe(' secret12 ')
  })
})
