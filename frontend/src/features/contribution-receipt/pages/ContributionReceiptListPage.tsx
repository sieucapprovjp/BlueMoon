import { Button, EmptyState, buttonVariants } from '@heroui/react'
import { useState } from 'react'
import { Link } from 'react-router'
import { ReceiptFiltersForm } from '@/features/payment-receipt/components/ReceiptFiltersForm'
import {
  EMPTY_RECEIPT_FILTERS,
  hasActiveReceiptFilters,
  toReceiptListQuery,
  type ReceiptFilters,
} from '@/features/payment-receipt/filters'
import { toApiError } from '@/lib/api/errors'
import { PageNav } from '@/components/ui/PageNav'
import { ErrorBanner, LoadingRows } from '@/components/ui/QueryState'
import { ContributionReceiptTable } from '../components/ContributionReceiptTable'
import { useContributionReceipts } from '../queries/contributionReceiptQueries'

const PAGE_SIZE = 20

export function ContributionReceiptListPage() {
  const [draft, setDraft] = useState<ReceiptFilters>(EMPTY_RECEIPT_FILTERS)
  const [applied, setApplied] = useState<ReceiptFilters>(EMPTY_RECEIPT_FILTERS)
  const [page, setPage] = useState(0)
  const receipts = useContributionReceipts(toReceiptListQuery(applied, page, PAGE_SIZE))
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
          <h1 className="text-2xl font-semibold">Phiếu đóng góp</h1>
          <p className="text-default-500">
            Đóng góp tự nguyện theo đợt ủng hộ, không tạo công nợ; mỗi phiếu gắn một đợt và một hộ
            đang cư trú.
          </p>
        </div>
        <Link to="/contribution-receipts/new" className={buttonVariants({ variant: 'primary' })}>
          Ghi nhận đóng góp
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
        numberPlaceholder="CON-0000"
      />

      {receipts.isPending ? <LoadingRows label="Đang tải phiếu đóng góp" /> : null}
      {receipts.error ? (
        <ErrorBanner
          title="Không tải được phiếu đóng góp"
          error={toApiError(receipts.error)}
          onRetry={() => void receipts.refetch()}
        />
      ) : null}

      {result && result.items.length === 0 ? (
        <EmptyState className="flex flex-col items-center gap-3 rounded-xl border border-default p-10 text-center">
          <h2 className="text-lg font-medium">Chưa có phiếu đóng góp nào</h2>
          <p className="text-default-500">
            {hasActiveReceiptFilters(applied)
              ? 'Không tìm thấy phiếu phù hợp với bộ lọc hiện tại.'
              : 'Kích hoạt một đợt ủng hộ rồi ghi nhận khoản đóng góp đầu tiên.'}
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
          <ContributionReceiptTable items={result.items} />
          <PageNav
            page={result.page}
            totalPages={result.totalPages}
            totalElements={result.totalElements}
            noun="phiếu"
            onPrevious={() => setPage((current) => Math.max(current - 1, 0))}
            onNext={() => setPage((current) => current + 1)}
          />
        </div>
      ) : null}
    </div>
  )
}
