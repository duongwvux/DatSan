import { reviewSchema } from '../review-schema'

describe('reviewSchema (Q12)', () => {
  it('số sao nguyên 1–5', () => {
    expect(reviewSchema.safeParse({ rating: 5, content: '' }).success).toBe(true)
    expect(reviewSchema.safeParse({ rating: 0, content: '' }).success).toBe(false)
    expect(reviewSchema.safeParse({ rating: 6, content: '' }).success).toBe(false)
    expect(reviewSchema.safeParse({ rating: 4.5, content: '' }).success).toBe(false)
  })

  it('nội dung tối đa 2000 ký tự', () => {
    expect(reviewSchema.safeParse({ rating: 4, content: 'a'.repeat(2001) }).success).toBe(false)
  })
})
