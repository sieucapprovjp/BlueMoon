import { EmptyState, buttonVariants } from '@heroui/react'
import { useState } from 'react'
import { Link } from 'react-router'
import { toApiError } from '@/lib/api/errors'
import { PageNav } from '@/components/ui/PageNav'
import { ErrorBanner, LoadingRows } from '@/components/ui/QueryState'
import { ChargeFiltersForm } from '../components/ChargeFiltersForm'
import { ChargeTable } from '../components/ChargeTable'
import { EMPTY_CHARGE_FILTERS, toChargeQuery, type ChargeFilters } from '../filters'
import { useMandatoryCharges } from '../queries/billingQueries'

export function ChargesPage() {
  const [draft, setDraft] = useState<ChargeFilters>(EMPTY_CHARGE_FILTERS)
  const [applied, setApplied] = useState<ChargeFilters>(EMPTY_CHARGE_FILTERS)
  const [page, setPage] = useState(0)
  const charges = useMandatoryCharges(toChargeQuery(applied, page))
  const result = charges.data

  function reset() {
    setDraft(EMPTY_CHARGE_FILTERS)
    setApplied(EMPTY_CHARGE_FILTERS)
    setPage(0)
  }

  return (
    <div className="flex flex-col gap-6 p-6">
      <header className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-2xl font-semibold">Khoản phí bắt buộc</h1>
          <p className="text-default-500">
            Phí dịch vụ và phí quản lý theo căn hộ, kèm tình trạng thu được tính từ các phiếu thu
            chưa hoàn tác.
          </p>
        </div>
        <Link to="/payment-receipts/new" className={buttonVariants({ variant: 'primary' })}>
          Lập phiếu thu
        </Link>
      </header>

      <ChargeFiltersForm
        value={draft}
        onChange={setDraft}
        onApply={() => {
          setApplied(draft)
          setPage(0)
        }}
        onReset={reset}
      />

      {charges.isPending ? <LoadingRows label="Đang tải khoản phí" /> : null}
      {charges.error ? (
        <ErrorBanner
          title="Không tải được khoản phí"
          error={toApiError(charges.error)}
          onRetry={() => void charges.refetch()}
        />
      ) : null}

      {result && result.items.length === 0 ? (
        <EmptyState className="flex flex-col items-center gap-3 rounded-xl border border-default p-10 text-center">
          <h2 className="text-lg font-medium">Không có khoản phí nào</h2>
          <p className="text-default-500">Chốt kỳ thu hoặc nới bộ lọc để xem khoản phí.</p>
        </EmptyState>
      ) : null}

      {result && result.items.length > 0 ? (
        <div className="flex flex-col gap-4">
          <ChargeTable items={result.items} />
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
