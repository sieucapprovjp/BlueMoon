import { Link } from 'react-router'
import { ErrorBanner } from '@/components/ui/QueryState'
import { useAuth } from '@/features/auth/useAuth'
import {
  useContributionStatistics,
  useMandatoryFeeStatistics,
  useParkingFeeStatistics,
  useUtilityChargeStatistics,
} from '@/features/statistics/queries/statisticsQueries'
import { currentYearToDateRange } from '@/features/statistics/yearToDate'
import { formatVnd } from '@/lib/format/currency'
import { toApiError } from '@/lib/api/errors'

export function OverviewPage() {
  const { account } = useAuth()
  const range = currentYearToDateRange()
  const mandatory = useMandatoryFeeStatistics({
    monthFrom: range.monthFrom,
    monthTo: range.monthTo,
  })
  const parking = useParkingFeeStatistics({
    monthFrom: range.monthFrom,
    monthTo: range.monthTo,
  })
  const utilities = useUtilityChargeStatistics({
    monthFrom: range.monthFrom,
    monthTo: range.monthTo,
  })
  const contributions = useContributionStatistics({
    paidFrom: range.paidFrom,
    paidTo: range.paidTo,
  })

  const cards = [
    {
      label: 'Phí bắt buộc đã thu',
      query: mandatory,
      value: mandatory.data ? formatVnd(mandatory.data.totals.netCollected) : undefined,
      errorTitle: 'Không tải được thống kê phí bắt buộc',
    },
    {
      label: 'Phí gửi xe đã thu',
      query: parking,
      value: parking.data ? formatVnd(parking.data.totals.netCollected) : undefined,
      errorTitle: 'Không tải được thống kê phí gửi xe',
    },
    {
      label: 'Phí tiện ích đã thu',
      query: utilities,
      value: utilities.data ? formatVnd(utilities.data.totals.netCollected) : undefined,
      errorTitle: 'Không tải được thống kê phí tiện ích',
    },
    {
      label: 'Đóng góp tự nguyện',
      query: contributions,
      value: contributions.data ? formatVnd(contributions.data.totalNetAmount) : undefined,
      errorTitle: 'Không tải được thống kê đóng góp',
    },
  ]

  return (
    <div className="flex flex-col gap-8 p-6">
      <header className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-2xl font-semibold">Tổng quan</h1>
          <p className="text-default-500 mt-1">
            Xin chào {account?.fullName}. Tình hình thu từ đầu năm đến{' '}
            {new Intl.DateTimeFormat('vi-VN', {
              month: 'long',
              year: 'numeric',
              timeZone: 'Asia/Ho_Chi_Minh',
            }).format(new Date())}
            .
          </p>
        </div>
        <Link
          to="/statistics"
          className="text-primary text-sm font-medium underline-offset-2 hover:underline"
        >
          Xem thống kê chi tiết
        </Link>
      </header>

      <section className="flex flex-col gap-3" aria-labelledby="overview-statistics">
        <h2 id="overview-statistics" className="text-lg font-semibold">
          Thu trong năm
        </h2>
        <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
          {cards.map(({ label, query, value, errorTitle }) => (
            <article
              key={label}
              className="min-w-0 rounded-xl border border-default bg-background p-4"
            >
              <h3 className="text-default-500 text-sm">{label}</h3>
              {query.isPending ? (
                <div
                  className="bg-default-100 mt-3 h-7 animate-pulse rounded"
                  role="status"
                  aria-label={`Đang tải ${label.toLowerCase()}`}
                />
              ) : null}
              {query.error ? (
                <div className="mt-3">
                  <ErrorBanner
                    title={errorTitle}
                    error={toApiError(query.error)}
                    onRetry={() => void query.refetch()}
                  />
                </div>
              ) : null}
              {value !== undefined ? <p className="mt-2 text-xl font-semibold">{value}</p> : null}
            </article>
          ))}
        </div>
      </section>

      <section className="flex flex-col gap-3" aria-labelledby="overview-shortcuts">
        <h2 id="overview-shortcuts" className="text-lg font-semibold">
          Truy cập nhanh
        </h2>
        <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-3">
          <Shortcut
            to="/billing/new"
            title="Tạo kỳ thu"
            description="Khởi tạo kỳ phí bắt buộc mới."
          />
          <Shortcut
            to="/payment-receipts/new"
            title="Lập phiếu thu"
            description="Ghi nhận khoản thu cho căn hộ."
          />
          <Shortcut to="/people/new" title="Thêm cư dân" description="Cập nhật thông tin cư dân." />
          <Shortcut
            to="/apartments/new"
            title="Thêm căn hộ"
            description="Quản lý căn hộ trong tòa nhà."
          />
          <Shortcut
            to="/contribution-campaigns"
            title="Quản lý đợt ủng hộ"
            description="Theo dõi các đợt đóng góp tự nguyện."
          />
          {account?.role === 'ACCOUNT_ADMIN' ? (
            <Shortcut
              to="/accounts"
              title="Quản lý tài khoản"
              description="Tạo và quản lý tài khoản nhân viên."
            />
          ) : null}
        </div>
      </section>
    </div>
  )
}

function Shortcut({ to, title, description }: { to: string; title: string; description: string }) {
  return (
    <Link
      to={to}
      className="hover:bg-default-50 rounded-xl border border-default bg-background p-4 transition-colors"
    >
      <span className="font-medium">{title}</span>
      <span className="text-default-500 mt-1 block text-sm">{description}</span>
    </Link>
  )
}
