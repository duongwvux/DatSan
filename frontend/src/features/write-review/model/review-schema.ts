import { z } from 'zod'

/** CreateReviewRequest: số sao nguyên 1–5, nội dung tối đa 2000 ký tự (mục 7). */
export const reviewSchema = z.object({
  rating: z.number().int().min(1, 'Hãy chọn số sao').max(5),
  content: z.string().trim().max(2000, 'Nội dung tối đa 2000 ký tự'),
})

export type ReviewValues = z.infer<typeof reviewSchema>
