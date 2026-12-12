import { Alert, Button, EmptyState, Skeleton, buttonVariants } from '@heroui/react'
import { useState } from 'react'
import { Link } from 'react-router'
import { toApiError } from '@/lib/api/errors'
import { FeeRateFiltersForm } from '../components/FeeRateFiltersForm'
import { FeeRateTable } from '../components/FeeRateTable'
import { EMPTY_FILTERS, hasActiveFilters, toListQuery, type FeeRateFilters } from '../filters'
import { useFeeRateList } from '../queries/feeRateQueries'

const PAGE_SIZE = 20

export function FeeRateListPage() {
  const [draft, setDraft] = useState<FeeRateFilters>(EMPTY_FILTERS)
  const [applied, setApplied] = useState<FeeRateFilters>(EMPTY_FILTERS)
  const [page, setPage] = useState(0)

  const ratesQuery = useFeeRateList(toListQuery(applied, page, PAGE_SIZE))
  const apiError = ratesQuery.error ? toApiError(ratesQuery.error) : null
  const result = ratesQuery.data
  const items = result?.items ?? []

  function applyFilters() {
    setApplied(draft)
    setPage(0)
  }

  function resetFilters() {
    setDraft(EMPTY_FILTERS)
    setApplied(EMPTY_FILTERS)
    setPage(0)
  }

  return (
    <div className="flex flex-col gap-6 p-6">
      <header className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-2xl font-semibold">Mức phí</h1>
          <p className="text-default-500">Phí dịch vụ và phí quản lý theo từng tháng hiệu lực.</p>
        </div>
        <Link to="/fee-rates/new" className={buttonVariants({ variant: 'primary' })}>
          Thêm mức phí
        </Link>
      </header>

      <FeeRateFiltersForm
        value={draft}
        onChange={setDraft}
        onApply={applyFilters}
        onReset={resetFilters}
      />

      {ratesQuery.isPending ? (
        <div className="flex flex-col gap-2" role="status" aria-label="Đang tải mức phí">
          {Array.from({ length: 5 }, (_, index) => (
            <Skeleton key={index} className="h-10 w-full rounded-md" />
          ))}
        </div>
      ) : null}

      {apiError ? (
        <Alert status="danger">
          <Alert.Content>
            <Alert.Title>Không tải được danh sách mức phí</Alert.Title>
            <Alert.Description>{apiError.message}</Alert.Description>
          </Alert.Content>
          <Button size="sm" variant="secondary" onPress={() => ratesQuery.refetch()}>
            Thử lại
          </Button>
        </Alert>
      ) : null}

      {result && items.length === 0 ? (
        <EmptyState className="flex flex-col items-center gap-3 rounded-xl border border-default p-10 text-center">
          <h2 className="text-lg font-medium">Chưa có mức phí nào</h2>
          <p className="text-default-500">
            {hasActiveFilters(applied)
              ? 'Không tìm thấy mức phí phù hợp với bộ lọc hiện tại.'
              : 'Cấu hình mức phí đầu tiên trước khi chốt kỳ thu phí.'}
          </p>
          {hasActiveFilters(applied) ? (
            <Button size="sm" variant="secondary" onPress={resetFilters}>
              Xóa lọc
            </Button>
          ) : (
            <Link
              to="/fee-rates/new"
              className={buttonVariants({ variant: 'primary', size: 'sm' })}
            >
              Thêm mức phí
            </Link>
          )}
        </EmptyState>
      ) : null}

      {result && items.length > 0 ? (
        <div className="flex flex-col gap-4">
          <FeeRateTable items={items} />
          <div className="flex flex-wrap items-center justify-between gap-3">
            <p className="text-default-500 text-sm">
              Trang {result.page + 1}/{Math.max(result.totalPages, 1)} · {result.totalElements} mức
              phí
            </p>
            <div className="flex gap-2">
              <Button
                size="sm"
                variant="secondary"
                isDisabled={page === 0}
                onPress={() => setPage((current) => Math.max(current - 1, 0))}
              >
                Trước
              </Button>
              <Button
                size="sm"
                variant="secondary"
                isDisabled={page + 1 >= result.totalPages}
                onPress={() => setPage((current) => current + 1)}
              >
                Sau
              </Button>
            </div>
          </div>
        </div>
      ) : null}
    </div>
  )
}
