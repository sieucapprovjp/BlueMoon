import { Button, EmptyState, Label, ListBox, Select, buttonVariants } from '@heroui/react'
import { useState } from 'react'
import { Link } from 'react-router'
import { toApiError } from '@/lib/api/errors'
import { PageNav } from '@/components/ui/PageNav'
import { ErrorBanner, LoadingRows } from '@/components/ui/QueryState'
import { ParkingRateTable } from '../components/ParkingRateTable'
import { PARKING_FEE_OPTIONS } from '../format'
import { useParkingRates } from '../queries/parkingFeeQueries'
import type { ParkingFeeCode } from '../types/parkingFee'

const ALL = 'ALL'
const PAGE_SIZE = 20

export function ParkingRatesPage() {
  const [feeCode, setFeeCode] = useState<'' | ParkingFeeCode>('')
  const [page, setPage] = useState(0)
  const rates = useParkingRates({ page, size: PAGE_SIZE, ...(feeCode ? { feeCode } : {}) })
  const result = rates.data

  return (
    <div className="flex flex-col gap-6 p-6">
      <header className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-2xl font-semibold">Mức phí gửi xe</h1>
          <p className="text-default-500">
            Đơn giá theo xe và theo tháng hiệu lực. Mức phí do Ban quản lý cấu hình; hệ thống không
            tự đặt giá mặc định, và phải có mức phí thì mới chốt được phí gửi xe của loại xe đó.
          </p>
        </div>
        <Link to="/parking-rates/new" className={buttonVariants({ variant: 'primary' })}>
          Thêm mức phí
        </Link>
      </header>

      <Select
        className="max-w-xs"
        selectedKey={feeCode || ALL}
        onSelectionChange={(key) => {
          setFeeCode(key === ALL ? '' : (String(key) as ParkingFeeCode))
          setPage(0)
        }}
      >
        <Label>Loại xe</Label>
        <Select.Trigger>
          <Select.Value />
          <Select.Indicator />
        </Select.Trigger>
        <Select.Popover>
          <ListBox>
            <ListBox.Item id={ALL} textValue="Tất cả loại xe">
              Tất cả loại xe
            </ListBox.Item>
            {PARKING_FEE_OPTIONS.map((option) => (
              <ListBox.Item key={option.id} id={option.id} textValue={option.label}>
                {option.label}
              </ListBox.Item>
            ))}
          </ListBox>
        </Select.Popover>
      </Select>

      {rates.isPending ? <LoadingRows label="Đang tải mức phí gửi xe" /> : null}
      {rates.error ? (
        <ErrorBanner
          title="Không tải được mức phí gửi xe"
          error={toApiError(rates.error)}
          onRetry={() => void rates.refetch()}
        />
      ) : null}

      {result && result.items.length === 0 ? (
        <EmptyState className="flex flex-col items-center gap-3 rounded-xl border border-default p-10 text-center">
          <h2 className="text-lg font-medium">Chưa có mức phí gửi xe nào</h2>
          <p className="text-default-500">
            Cấu hình mức phí cho từng loại xe trước khi chốt phí gửi xe hằng tháng.
          </p>
          {feeCode ? (
            <Button size="sm" variant="secondary" onPress={() => setFeeCode('')}>
              Xóa lọc
            </Button>
          ) : (
            <Link
              to="/parking-rates/new"
              className={buttonVariants({ variant: 'primary', size: 'sm' })}
            >
              Thêm mức phí
            </Link>
          )}
        </EmptyState>
      ) : null}

      {result && result.items.length > 0 ? (
        <div className="flex flex-col gap-4">
          <ParkingRateTable items={result.items} />
          <PageNav
            page={result.page}
            totalPages={result.totalPages}
            totalElements={result.totalElements}
            noun="mức phí"
            onPrevious={() => setPage((current) => Math.max(current - 1, 0))}
            onNext={() => setPage((current) => current + 1)}
          />
        </div>
      ) : null}
    </div>
  )
}
