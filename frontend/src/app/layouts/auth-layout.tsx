import { Link, Outlet, ScrollRestoration } from 'react-router'
import { routes } from '@/shared/config'
import { Logo } from '@/shared/ui'

/**
 * Khung chung cho các trang xác thực (đăng nhập, đăng ký, xác thực email, quên/đặt lại mật khẩu,
 * callback Google): cột form bên trái, ảnh sân bên phải (màn hình lớn).
 */
export function AuthLayout() {
  return (
    <div className="grid min-h-dvh lg:grid-cols-[1fr_minmax(0,42%)]">
      <div className="flex flex-col px-6 py-8 sm:px-12">
        <Link to={routes.home} className="w-fit" aria-label="DatSan — Trang chủ">
          <Logo />
        </Link>
        <main className="mx-auto flex w-full max-w-xl flex-1 flex-col justify-center py-10">
          <Outlet />
        </main>
      </div>
      <figure className="relative hidden overflow-clip bg-court-green lg:block">
        <img
          src="/images/pickleball-courts.jpg"
          alt="Dãy sân pickleball ngoài trời, lòng sân xanh dương, viền xanh lá, lưới căng giữa sân"
          className="absolute inset-0 size-full object-cover"
        />
      </figure>
      <ScrollRestoration />
    </div>
  )
}
