import { EmptyState, buttonVariants } from '@heroui/react'
import { useState } from 'react'
import { Link } from 'react-router'
import { toApiError } from '@/lib/api/errors'
import { PageNav } from '@/components/ui/PageNav'
import { ErrorBanner, LoadingRows } from '@/components/ui/QueryState'
import { CycleTable } from '../components/CycleTable'
import { useBillingCycles } from '../queries/billingQueries'

const PAGE_SIZE = 12

export function BillingCyclesPage() {
  const [page, setPage] = useState(0)
  const cycles = useBillingCycles({ page, size: PAGE_SIZE })
  const result = cycles.data

  return (
    <div className="flex flex-col gap-6 p-6">
      <header className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-2xl font-semibold">Kỳ thu phí</h1>
          <p className="text-default-500">
            Mỗi tháng chốt một kỳ: phí dịch vụ và phí quản lý của mọi căn hộ đang hoạt động.
          </p>
        </div>
        <div className="flex gap-2">
          <Link to="/charges" className={buttonVariants({ variant: 'secondary' })}>
            Khoản phí
          </Link>
          <Link to="/billing/new" className={buttonVariants({ variant: 'primary' })}>
            Chốt kỳ thu mới
          </Link>
        </div>
      </header>

      {cycles.isPending ? <LoadingRows label="Đang tải kỳ thu phí" /> : null}
      {cycles.error ? (
        <ErrorBanner
          title="Không tải được danh sách kỳ thu"
          error={toApiError(cycles.error)}
          onRetry={() => void cycles.refetch()}
        />
      ) : null}

      {result && result.items.length === 0 ? (
        <EmptyState className="flex flex-col items-center gap-3 rounded-xl border border-default p-10 text-center">
          <h2 className="text-lg font-medium">Chưa chốt kỳ thu nào</h2>
          <p className="text-default-500">Cấu hình mức phí trước, sau đó chốt kỳ thu đầu tiên.</p>
          <Link to="/billing/new" className={buttonVariants({ variant: 'primary', size: 'sm' })}>
            Chốt kỳ thu mới
          </Link>
        </EmptyState>
      ) : null}

      {result && result.items.length > 0 ? (
        <div className="flex flex-col gap-4">
          <CycleTable items={result.items} />
          <PageNav
            page={result.page}
            totalPages={result.totalPages}
            totalElements={result.totalElements}
            noun="kỳ thu"
            onPrevious={() => setPage((current) => Math.max(current - 1, 0))}
            onNext={() => setPage((current) => current + 1)}
          />
        </div>
      ) : null}
    </div>
  )
}
