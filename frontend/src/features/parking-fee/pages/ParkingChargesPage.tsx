import { EmptyState, buttonVariants } from '@heroui/react'
import { useState } from 'react'
import { Link } from 'react-router'
import { toApiError } from '@/lib/api/errors'
import { PageNav } from '@/components/ui/PageNav'
import { ErrorBanner, LoadingRows } from '@/components/ui/QueryState'
import { ParkingChargeFiltersForm } from '../components/ParkingChargeFiltersForm'
import { ParkingChargeTable } from '../components/ParkingChargeTable'
import {
  EMPTY_PARKING_CHARGE_FILTERS,
  toParkingChargeQuery,
  type ParkingChargeFilters,
} from '../filters'
import { useParkingCharges } from '../queries/parkingFeeQueries'

export function ParkingChargesPage() {
  const [draft, setDraft] = useState<ParkingChargeFilters>(EMPTY_PARKING_CHARGE_FILTERS)
  const [applied, setApplied] = useState<ParkingChargeFilters>(EMPTY_PARKING_CHARGE_FILTERS)
  const [page, setPage] = useState(0)
  const charges = useParkingCharges(toParkingChargeQuery(applied, page))
  const result = charges.data

  function reset() {
    setDraft(EMPTY_PARKING_CHARGE_FILTERS)
    setApplied(EMPTY_PARKING_CHARGE_FILTERS)
    setPage(0)
  }

  return (
    <div className="flex flex-col gap-6 p-6">
      <header className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-2xl font-semibold">Phí gửi xe</h1>
          <p className="text-default-500">
            Mỗi xe một khoản phí cho mỗi tháng, do chủ sở hữu căn hộ vào ngày đầu tháng nộp; tình
            trạng thu tính từ các phiếu thu chưa hoàn tác.
          </p>
        </div>
        <div className="flex flex-wrap gap-2">
          <Link to="/parking-charges/new" className={buttonVariants({ variant: 'secondary' })}>
            Chốt phí gửi xe
          </Link>
          <Link to="/payment-receipts/new" className={buttonVariants({ variant: 'primary' })}>
            Lập phiếu thu
          </Link>
        </div>
      </header>

      <ParkingChargeFiltersForm
        value={draft}
        onChange={setDraft}
        onApply={() => {
          setApplied(draft)
          setPage(0)
        }}
        onReset={reset}
      />

      {charges.isPending ? <LoadingRows label="Đang tải phí gửi xe" /> : null}
      {charges.error ? (
        <ErrorBanner
          title="Không tải được phí gửi xe"
          error={toApiError(charges.error)}
          onRetry={() => void charges.refetch()}
        />
      ) : null}

      {result && result.items.length === 0 ? (
        <EmptyState className="flex flex-col items-center gap-3 rounded-xl border border-default p-10 text-center">
          <h2 className="text-lg font-medium">Không có khoản phí gửi xe nào</h2>
          <p className="text-default-500">Chốt phí gửi xe của một tháng hoặc nới bộ lọc.</p>
        </EmptyState>
      ) : null}

      {result && result.items.length > 0 ? (
        <div className="flex flex-col gap-4">
          <ParkingChargeTable items={result.items} />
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
