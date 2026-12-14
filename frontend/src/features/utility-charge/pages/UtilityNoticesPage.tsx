import { EmptyState, buttonVariants } from '@heroui/react'
import { useState } from 'react'
import { Link } from 'react-router'
import { toApiError } from '@/lib/api/errors'
import { PageNav } from '@/components/ui/PageNav'
import { ErrorBanner, LoadingRows } from '@/components/ui/QueryState'
import { UtilityFiltersForm } from '../components/UtilityFiltersForm'
import { UtilityNoticeTable } from '../components/UtilityNoticeTable'
import { EMPTY_UTILITY_FILTERS, toNoticeQuery, type UtilityFilters } from '../filters'
import { useUtilityNotices } from '../queries/utilityChargeQueries'

export function UtilityNoticesPage() {
  const [draft, setDraft] = useState<UtilityFilters>(EMPTY_UTILITY_FILTERS)
  const [applied, setApplied] = useState<UtilityFilters>(EMPTY_UTILITY_FILTERS)
  const [page, setPage] = useState(0)
  const notices = useUtilityNotices(toNoticeQuery(applied, page))
  const result = notices.data

  function reset() {
    setDraft(EMPTY_UTILITY_FILTERS)
    setApplied(EMPTY_UTILITY_FILTERS)
    setPage(0)
  }

  return (
    <div className="flex flex-col gap-6 p-6">
      <header className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-2xl font-semibold">Thông báo tiện ích</h1>
          <p className="text-default-500">
            Thông báo điện, nước, internet của nhà cung cấp. Mỗi thông báo hợp lệ sinh một khoản phí
            cho chủ sở hữu căn hộ; số tiền lấy đúng theo thông báo, hệ thống không tự tính từ chỉ
            số.
          </p>
        </div>
        <div className="flex flex-wrap gap-2">
          <Link to="/utility-charges" className={buttonVariants({ variant: 'secondary' })}>
            Xem phí tiện ích
          </Link>
          <Link to="/utility-notices/new" className={buttonVariants({ variant: 'primary' })}>
            Ghi thông báo
          </Link>
        </div>
      </header>

      <UtilityFiltersForm
        mode="notices"
        value={draft}
        onChange={setDraft}
        onApply={() => {
          setApplied(draft)
          setPage(0)
        }}
        onReset={reset}
      />

      {notices.isPending ? <LoadingRows label="Đang tải thông báo tiện ích" /> : null}
      {notices.error ? (
        <ErrorBanner
          title="Không tải được thông báo tiện ích"
          error={toApiError(notices.error)}
          onRetry={() => void notices.refetch()}
        />
      ) : null}

      {result && result.items.length === 0 ? (
        <EmptyState className="flex flex-col items-center gap-3 rounded-xl border border-default p-10 text-center">
          <h2 className="text-lg font-medium">Chưa có thông báo tiện ích nào</h2>
          <p className="text-default-500">
            Ghi thông báo đầu tiên nhận được từ nhà cung cấp hoặc nới bộ lọc.
          </p>
        </EmptyState>
      ) : null}

      {result && result.items.length > 0 ? (
        <div className="flex flex-col gap-4">
          <UtilityNoticeTable items={result.items} />
          <PageNav
            page={result.page}
            totalPages={result.totalPages}
            totalElements={result.totalElements}
            noun="thông báo"
            onPrevious={() => setPage((current) => Math.max(current - 1, 0))}
            onNext={() => setPage((current) => current + 1)}
          />
        </div>
      ) : null}
    </div>
  )
}
