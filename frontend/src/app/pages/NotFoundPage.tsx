import { Link } from 'react-router'

export function NotFoundPage() {
  return (
    <main className="flex flex-1 flex-col items-center justify-center gap-4 p-6">
      <h1 className="text-3xl font-semibold">404</h1>
      <p className="text-gray-600">Không tìm thấy trang bạn yêu cầu.</p>
      <Link to="/" className="text-primary-600 hover:underline">
        Về trang chủ
      </Link>
    </main>
  )
}
