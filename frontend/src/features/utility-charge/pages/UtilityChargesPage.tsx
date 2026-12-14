import { EmptyState, buttonVariants } from '@heroui/react'
import { useState } from 'react'
import { Link } from 'react-router'
import { toApiError } from '@/lib/api/errors'
import { PageNav } from '@/components/ui/PageNav'
import { ErrorBanner, LoadingRows } from '@/components/ui/QueryState'
import { UtilityChargeTable } from '../components/UtilityChargeTable'
import { UtilityFiltersForm } from '../components/UtilityFiltersForm'
import { EMPTY_UTILITY_FILTERS, toUtilityChargeQuery, type UtilityFilters } from '../filters'
import { useUtilityCharges } from '../queries/utilityChargeQueries'

export function UtilityChargesPage() {
  const [draft, setDraft] = useState<UtilityFilters>(EMPTY_UTILITY_FILTERS)
  const [applied, setApplied] = useState<UtilityFilters>(EMPTY_UTILITY_FILTERS)
  const [page, setPage] = useState(0)
  const charges = useUtilityCharges(toUtilityChargeQuery(applied, page))
  const result = charges.data

  function reset() {
    setDraft(EMPTY_UTILITY_FILTERS)
    setApplied(EMPTY_UTILITY_FILTERS)
    setPage(0)
  }

  return (
    <div className="flex flex-col gap-6 p-6">
      <header className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-2xl font-semibold">Phí tiện ích</h1>
          <p className="text-default-500">
            Các khoản phí điện, nước, internet sinh từ thông báo. Hủy hoặc thay thế khoản phí được
            thực hiện ở thông báo tương ứng.
          </p>
        </div>
        <div className="flex flex-wrap gap-2">
          <Link to="/utility-notices" className={buttonVariants({ variant: 'secondary' })}>
            Thông báo tiện ích
          </Link>
          <Link to="/payment-receipts/new" className={buttonVariants({ variant: 'primary' })}>
            Lập phiếu thu
          </Link>
        </div>
      </header>

      <UtilityFiltersForm
        mode="charges"
        value={draft}
        onChange={setDraft}
        onApply={() => {
          setApplied(draft)
          setPage(0)
        }}
        onReset={reset}
      />

      {charges.isPending ? <LoadingRows label="Đang tải phí tiện ích" /> : null}
      {charges.error ? (
        <ErrorBanner
          title="Không tải được phí tiện ích"
          error={toApiError(charges.error)}
          onRetry={() => void charges.refetch()}
        />
      ) : null}

      {result && result.items.length === 0 ? (
        <EmptyState className="flex flex-col items-center gap-3 rounded-xl border border-default p-10 text-center">
          <h2 className="text-lg font-medium">Không có khoản phí tiện ích nào</h2>
          <p className="text-default-500">Ghi thông báo tiện ích hoặc nới bộ lọc.</p>
        </EmptyState>
      ) : null}

      {result && result.items.length > 0 ? (
        <div className="flex flex-col gap-4">
          <UtilityChargeTable items={result.items} />
          <PageNav
            page={result.page}
            totalPages={result.totalPages}
            totalElements={result.totalElements}
            noun="khoản phí"
            onPrevious={() => setPage((current) => Math.max(current - 1, 0))}
            onNext={() => setPage((current) => current + 1)}
          />
        </div>
      ) : null}
    </div>
  )
}
