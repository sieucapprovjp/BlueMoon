import { Alert, Button, EmptyState, Skeleton, buttonVariants } from '@heroui/react'
import { useState } from 'react'
import { Link } from 'react-router'
import { toApiError } from '@/lib/api/errors'
import { PersonFiltersForm } from '../components/PersonFiltersForm'
import { PersonTable } from '../components/PersonTable'
import {
  EMPTY_FILTERS,
  hasActiveFilters,
  toListQuery,
  validateFilters,
  type PersonFilters,
} from '../filters'
import { usePersonList } from '../queries/personQueries'

const PAGE_SIZE = 20

export function PersonListPage() {
  const [draft, setDraft] = useState<PersonFilters>(EMPTY_FILTERS)
  const [applied, setApplied] = useState<PersonFilters>(EMPTY_FILTERS)
  const [page, setPage] = useState(0)
  const [filterError, setFilterError] = useState<string | null>(null)

  const peopleQuery = usePersonList(toListQuery(applied, page, PAGE_SIZE))
  const apiError = peopleQuery.error ? toApiError(peopleQuery.error) : null
  const result = peopleQuery.data

  function applyFilters() {
    const message = validateFilters(draft)
    setFilterError(message)
    if (message) return

    setApplied(draft)
    setPage(0)
  }

  function resetFilters() {
    setDraft(EMPTY_FILTERS)
    setApplied(EMPTY_FILTERS)
    setFilterError(null)
    setPage(0)
  }

  return (
    <div className="flex flex-col gap-6 p-6">
      <header className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-2xl font-semibold">Cư dân</h1>
          <p className="text-default-500">
            Quản lý danh sách cư dân, thông tin cá nhân và trạng thái hoạt động.
          </p>
        </div>
        <Link to="/people/new" className={buttonVariants({ variant: 'primary' })}>
          Thêm cư dân
        </Link>
      </header>

      <PersonFiltersForm
        value={draft}
        onChange={setDraft}
        onApply={applyFilters}
        onReset={resetFilters}
      />

      {filterError ? (
        <Alert status="warning">
          <Alert.Content>
            <Alert.Description>{filterError}</Alert.Description>
          </Alert.Content>
        </Alert>
      ) : null}

      {peopleQuery.isPending ? (
        <div className="flex flex-col gap-2" role="status" aria-label="Đang tải danh sách cư dân">
          {Array.from({ length: 5 }, (_, index) => (
            <Skeleton key={index} className="h-10 w-full rounded-md" />
          ))}
        </div>
      ) : null}

      {apiError ? (
        <Alert status="danger">
          <Alert.Content>
            <Alert.Title>Không tải được danh sách cư dân</Alert.Title>
            <Alert.Description>{apiError.message}</Alert.Description>
          </Alert.Content>
          <Button size="sm" variant="secondary" onPress={() => peopleQuery.refetch()}>
            Thử lại
          </Button>
        </Alert>
      ) : null}

      {result && result.items.length === 0 ? (
        <EmptyState className="flex flex-col items-center gap-3 rounded-xl border border-default p-10 text-center">
          <h2 className="text-lg font-medium">Chưa có cư dân nào</h2>
          <p className="text-default-500">
            {hasActiveFilters(applied)
              ? 'Không tìm thấy cư dân phù hợp với bộ lọc hiện tại.'
              : 'Bắt đầu bằng việc thêm cư dân đầu tiên.'}
          </p>
          {hasActiveFilters(applied) ? (
            <Button size="sm" variant="secondary" onPress={resetFilters}>
              Xóa lọc
            </Button>
          ) : (
            <Link to="/people/new" className={buttonVariants({ variant: 'primary', size: 'sm' })}>
              Thêm cư dân
            </Link>
          )}
        </EmptyState>
      ) : null}

      {result && result.items.length > 0 ? (
        <div className="flex flex-col gap-4">
          <PersonTable items={result.items} />
          <div className="flex flex-wrap items-center justify-between gap-3">
            <p className="text-default-500 text-sm">
              Trang {result.page.page + 1}/{Math.max(result.page.totalPages, 1)} ·{' '}
              {result.page.totalElements} cư dân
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
                isDisabled={page + 1 >= result.page.totalPages}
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
