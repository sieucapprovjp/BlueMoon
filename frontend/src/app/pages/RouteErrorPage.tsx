export function RouteErrorPage() {
  return (
    <main className="flex flex-1 flex-col items-center justify-center gap-4 p-6" role="alert">
      <h1 className="text-2xl font-semibold">Không tải được trang</h1>
      <p className="text-gray-600">
        Đã xảy ra lỗi khi mở trang này, có thể do mất kết nối hoặc ứng dụng vừa được cập nhật.
      </p>
      <button
        type="button"
        className="text-primary-600 hover:underline"
        onClick={() => window.location.reload()}
      >
        Tải lại trang
      </button>
    </main>
  )
}
