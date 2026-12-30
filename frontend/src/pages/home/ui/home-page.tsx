import { FeaturedVenues } from '@/widgets/featured-venues'
import { BookingSteps } from './booking-steps'
import { Hero } from './hero'
import { OwnerCta } from './owner-cta'

/**
 * Trang chủ (F10). Mỗi phần là một mảng màu lấy từ mặt sân: thảm cầu lông, sân pickleball,
 * nền vạch phấn, rồi lại xanh thảm ở phần cuối.
 */
export function HomePage() {
  return (
    <>
      <Hero />
      <FeaturedVenues />
      <BookingSteps />
      <OwnerCta />
    </>
  )
}
