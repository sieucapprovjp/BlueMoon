import { Button, EmptyState, buttonVariants } from '@heroui/react'
import { useState } from 'react'
import { Link } from 'react-router'
import { toApiError } from '@/lib/api/errors'
import { PageNav } from '@/components/ui/PageNav'
import { ErrorBanner, LoadingRows } from '@/components/ui/QueryState'
import { PaymentReceiptTable } from '../components/PaymentReceiptTable'
import { ReceiptFiltersForm } from '@/features/payment-receipt/components/ReceiptFiltersForm'
import {
  EMPTY_RECEIPT_FILTERS,
  hasActiveReceiptFilters,
  toReceiptListQuery,
  type ReceiptFilters,
} from '@/features/payment-receipt/filters'
import { usePaymentReceipts } from '../queries/paymentReceiptQueries'

const PAGE_SIZE = 20

export function PaymentReceiptListPage() {
  const [draft, setDraft] = useState<ReceiptFilters>(EMPTY_RECEIPT_FILTERS)
  const [applied, setApplied] = useState<ReceiptFilters>(EMPTY_RECEIPT_FILTERS)
  const [page, setPage] = useState(0)
  const receipts = usePaymentReceipts(toReceiptListQuery(applied, page, PAGE_SIZE))
  const result = receipts.data

  function reset() {
    setDraft(EMPTY_RECEIPT_FILTERS)
    setApplied(EMPTY_RECEIPT_FILTERS)
    setPage(0)
  }

  return (
    <div className="flex flex-col gap-6 p-6">
      <header className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-2xl font-semibold">Phiếu thu phí</h1>
          <p className="text-default-500">
            Phiếu thu phí bắt buộc không sửa được; nhập sai thì hoàn tác một lần kèm lý do.
          </p>
        </div>
        <Link to="/payment-receipts/new" className={buttonVariants({ variant: 'primary' })}>
          Lập phiếu thu
        </Link>
      </header>

      <ReceiptFiltersForm
        value={draft}
        onChange={setDraft}
        onApply={() => {
          setApplied(draft)
          setPage(0)
        }}
        onReset={reset}
      />

      {receipts.isPending ? <LoadingRows label="Đang tải phiếu thu" /> : null}
      {receipts.error ? (
        <ErrorBanner
          title="Không tải được phiếu thu"
          error={toApiError(receipts.error)}
          onRetry={() => void receipts.refetch()}
        />
      ) : null}

      {result && result.items.length === 0 ? (
        <EmptyState className="flex flex-col items-center gap-3 rounded-xl border border-default p-10 text-center">
          <h2 className="text-lg font-medium">Chưa có phiếu thu nào</h2>
          <p className="text-default-500">
            {hasActiveReceiptFilters(applied)
              ? 'Không tìm thấy phiếu thu phù hợp với bộ lọc hiện tại.'
              : 'Lập phiếu thu đầu tiên sau khi đã chốt kỳ thu.'}
          </p>
          {hasActiveReceiptFilters(applied) ? (
            <Button size="sm" variant="secondary" onPress={reset}>
              Xóa lọc
            </Button>
          ) : null}
        </EmptyState>
      ) : null}

      {result && result.items.length > 0 ? (
        <div className="flex flex-col gap-4">
          <PaymentReceiptTable items={result.items} />
          <PageNav
            page={result.page}
            totalPages={result.totalPages}
            totalElements={result.totalElements}
            noun="phiếu thu"
            onPrevious={() => setPage((current) => Math.max(current - 1, 0))}
            onNext={() => setPage((current) => current + 1)}
          />
        </div>
      ) : null}
    </div>
  )
}
