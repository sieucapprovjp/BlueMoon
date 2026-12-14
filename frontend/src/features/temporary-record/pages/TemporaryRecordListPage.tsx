import { Alert, Button, EmptyState, Skeleton, buttonVariants } from '@heroui/react'
import { useState } from 'react'
import { Link } from 'react-router'
import { toApiError } from '@/lib/api/errors'
import { ExportButton } from '@/components/ui/ExportButton'
import { TemporaryRecordFiltersForm } from '../components/TemporaryRecordFiltersForm'
import { TemporaryRecordTable } from '../components/TemporaryRecordTable'
import {
  EMPTY_FILTERS,
  hasActiveFilters,
  toListQuery,
  type TemporaryRecordFilters,
} from '../filters'
import { KIND_COPY } from '../format'
import {
  useApartmentCodes,
  usePersonNames,
  useTemporaryRecordList,
} from '../queries/temporaryRecordQueries'
import type { TemporaryRecordKind } from '../types/temporaryRecord'

const PAGE_SIZE = 20
const KIND_PATH: Record<TemporaryRecordKind, string> = {
  absence: '/api/v1/temporary-absences',
  residence: '/api/v1/temporary-residences',
}

interface TemporaryRecordListPageProps {
  kind: TemporaryRecordKind
}

export function TemporaryRecordListPage({ kind }: TemporaryRecordListPageProps) {
  const copy = KIND_COPY[kind]
  const [draft, setDraft] = useState<TemporaryRecordFilters>(EMPTY_FILTERS)
  const [applied, setApplied] = useState<TemporaryRecordFilters>(EMPTY_FILTERS)
  const [page, setPage] = useState(0)

  const recordsQuery = useTemporaryRecordList(kind, toListQuery(applied, page, PAGE_SIZE))
  const apiError = recordsQuery.error ? toApiError(recordsQuery.error) : null
  const result = recordsQuery.data
  const items = result?.items ?? []
  const personNames = usePersonNames(items.map((record) => record.personId))
  const apartmentCodes = useApartmentCodes(
    items.flatMap((record) => ('apartmentId' in record ? [record.apartmentId] : [])),
  )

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
          <h1 className="text-2xl font-semibold">{copy.title}</h1>
          <p className="text-default-500">{copy.description}</p>
        </div>
        <div className="flex flex-wrap gap-2">
          <ExportButton
            label="Xuất CSV"
            path={`${KIND_PATH[kind]}/export`}
            params={{
              personId: applied.personId,
              householdId: applied.householdId.trim(),
              status: applied.status === 'ALL' ? undefined : applied.status,
              dateFrom: applied.dateFrom,
              dateTo: applied.dateTo,
            }}
            filename={`${copy.listPath.split('/').pop() ?? 'ban-ghi'}.csv`}
          />
          <Link to={copy.newPath} className={buttonVariants({ variant: 'primary' })}>
            {`Đăng ký ${copy.title.toLowerCase()}`}
          </Link>
        </div>
      </header>

      <TemporaryRecordFiltersForm
        value={draft}
        onChange={setDraft}
        onApply={applyFilters}
        onReset={resetFilters}
      />

      {recordsQuery.isPending ? (
        <div className="flex flex-col gap-2" role="status" aria-label={`Đang tải ${copy.noun}`}>
          {Array.from({ length: 5 }, (_, index) => (
            <Skeleton key={index} className="h-10 w-full rounded-md" />
          ))}
        </div>
      ) : null}

      {apiError ? (
        <Alert status="danger">
          <Alert.Content>
            <Alert.Title>{`Không tải được danh sách ${copy.noun}`}</Alert.Title>
            <Alert.Description>{apiError.message}</Alert.Description>
          </Alert.Content>
          <Button size="sm" variant="secondary" onPress={() => recordsQuery.refetch()}>
            Thử lại
          </Button>
        </Alert>
      ) : null}

      {result && items.length === 0 ? (
        <EmptyState className="flex flex-col items-center gap-3 rounded-xl border border-default p-10 text-center">
          <h2 className="text-lg font-medium">{`Chưa có ${copy.noun} nào`}</h2>
          <p className="text-default-500">
            {hasActiveFilters(applied)
              ? `Không tìm thấy ${copy.noun} phù hợp với bộ lọc hiện tại.`
              : `Bắt đầu bằng việc đăng ký ${copy.noun} đầu tiên.`}
          </p>
          {hasActiveFilters(applied) ? (
            <Button size="sm" variant="secondary" onPress={resetFilters}>
              Xóa lọc
            </Button>
          ) : (
            <Link to={copy.newPath} className={buttonVariants({ variant: 'primary', size: 'sm' })}>
              {`Đăng ký ${copy.title.toLowerCase()}`}
            </Link>
          )}
        </EmptyState>
      ) : null}

      {result && items.length > 0 ? (
        <div className="flex flex-col gap-4">
          <TemporaryRecordTable
            kind={kind}
            items={items}
            personNames={personNames}
            apartmentCodes={apartmentCodes}
          />
          <div className="flex flex-wrap items-center justify-between gap-3">
            <p className="text-default-500 text-sm">
              Trang {result.page + 1}/{Math.max(result.totalPages, 1)} · {result.totalElements}{' '}
              {copy.noun}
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
