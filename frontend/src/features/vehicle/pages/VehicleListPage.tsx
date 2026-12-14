import { Button, EmptyState, buttonVariants } from '@heroui/react'
import { useState } from 'react'
import { Link } from 'react-router'
import { toApiError } from '@/lib/api/errors'
import { PageNav } from '@/components/ui/PageNav'
import { ErrorBanner, LoadingRows } from '@/components/ui/QueryState'
import { VehicleFiltersForm } from '../components/VehicleFiltersForm'
import { VehicleTable } from '../components/VehicleTable'
import {
  EMPTY_VEHICLE_FILTERS,
  hasActiveVehicleFilters,
  toVehicleQuery,
  type VehicleFilters,
} from '../filters'
import { useVehicleList } from '../queries/vehicleQueries'

export function VehicleListPage() {
  const [draft, setDraft] = useState<VehicleFilters>(EMPTY_VEHICLE_FILTERS)
  const [applied, setApplied] = useState<VehicleFilters>(EMPTY_VEHICLE_FILTERS)
  const [page, setPage] = useState(0)
  const vehicles = useVehicleList(toVehicleQuery(applied, page))
  const result = vehicles.data

  function reset() {
    setDraft(EMPTY_VEHICLE_FILTERS)
    setApplied(EMPTY_VEHICLE_FILTERS)
    setPage(0)
  }

  return (
    <div className="flex flex-col gap-6 p-6">
      <header className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-2xl font-semibold">Phương tiện</h1>
          <p className="text-default-500">
            Xe máy và ô tô đăng ký gửi tại tòa nhà theo hộ gia đình. Phí gửi xe được tính theo từng
            xe còn đăng ký vào ngày đầu tháng.
          </p>
        </div>
        <Link to="/vehicles/new" className={buttonVariants({ variant: 'primary' })}>
          Đăng ký xe
        </Link>
      </header>

      <VehicleFiltersForm
        value={draft}
        onChange={setDraft}
        onApply={() => {
          setApplied(draft)
          setPage(0)
        }}
        onReset={reset}
      />

      {vehicles.isPending ? <LoadingRows label="Đang tải phương tiện" /> : null}
      {vehicles.error ? (
        <ErrorBanner
          title="Không tải được danh sách phương tiện"
          error={toApiError(vehicles.error)}
          onRetry={() => void vehicles.refetch()}
        />
      ) : null}

      {result && result.items.length === 0 ? (
        <EmptyState className="flex flex-col items-center gap-3 rounded-xl border border-default p-10 text-center">
          <h2 className="text-lg font-medium">Chưa có phương tiện nào</h2>
          <p className="text-default-500">
            {hasActiveVehicleFilters(applied)
              ? 'Không tìm thấy phương tiện phù hợp với bộ lọc hiện tại.'
              : 'Đăng ký phương tiện đầu tiên của một hộ gia đình.'}
          </p>
          {hasActiveVehicleFilters(applied) ? (
            <Button size="sm" variant="secondary" onPress={reset}>
              Xóa lọc
            </Button>
          ) : (
            <Link to="/vehicles/new" className={buttonVariants({ variant: 'primary', size: 'sm' })}>
              Đăng ký xe
            </Link>
          )}
        </EmptyState>
      ) : null}

      {result && result.items.length > 0 ? (
        <div className="flex flex-col gap-4">
          <VehicleTable items={result.items} />
          <PageNav
            page={result.page}
            totalPages={result.totalPages}
            totalElements={result.totalElements}
            noun="phương tiện"
            onPrevious={() => setPage((current) => Math.max(current - 1, 0))}
            onNext={() => setPage((current) => current + 1)}
          />
        </div>
      ) : null}
    </div>
  )
}
