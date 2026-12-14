import { Button, FieldError, Input, Label, TextField } from '@heroui/react'
import { useState } from 'react'
import { isFirstOfMonth } from '@/features/fee-rate/validation'
import { ParkingChargeTable } from '@/features/parking-fee/components/ParkingChargeTable'
import { useParkingCharges } from '@/features/parking-fee/queries/parkingFeeQueries'
import type { ParkingCharge } from '@/features/parking-fee/types/parkingFee'
import { PageNav } from '@/components/ui/PageNav'
import { ErrorBanner, LoadingRows } from '@/components/ui/QueryState'
import { toApiError } from '@/lib/api/errors'

interface ParkingChargePickerProps {
  initialMonth?: string
  selectedIds: Set<string>
  onAdd: (charge: ParkingCharge) => void
}

const PAGE_SIZE = 10

/** Lists collectable parking charges of one month and adds them as receipt lines. */
export function ParkingChargePicker({
  initialMonth = '',
  selectedIds,
  onAdd,
}: ParkingChargePickerProps) {
  const [month, setMonth] = useState(initialMonth)
  const [page, setPage] = useState(0)
  const monthError = month && !isFirstOfMonth(month) ? 'Chọn ngày đầu tiên của tháng.' : undefined
  const enabled = Boolean(month) && !monthError
  const charges = useParkingCharges(
    { page, size: PAGE_SIZE, sort: 'billingMonth,desc', billingMonth: month, status: 'ACTIVE' },
    enabled,
  )
  const collectable = (charges.data?.items ?? []).filter((charge) => charge.outstandingAmount > 0)

  return (
    <div className="flex flex-col gap-4">
      <TextField
        value={month}
        onChange={(value) => {
          setMonth(value)
          setPage(0)
        }}
        type="date"
        isInvalid={Boolean(monthError)}
        className="max-w-xs"
      >
        <Label>Tháng thu phí gửi xe (ngày đầu tháng)</Label>
        <Input />
        <FieldError>{monthError}</FieldError>
      </TextField>

      {!enabled ? (
        <p className="text-default-500 text-sm">Chọn tháng để xem phí gửi xe còn phải thu.</p>
      ) : null}
      {enabled && charges.isPending ? <LoadingRows label="Đang tải phí gửi xe" /> : null}
      {charges.error ? (
        <ErrorBanner
          title="Không tải được phí gửi xe"
          error={toApiError(charges.error)}
          onRetry={() => void charges.refetch()}
        />
      ) : null}
      {charges.data && collectable.length === 0 ? (
        <p className="text-default-500 text-sm">
          Không còn phí gửi xe nào cần thu trong trang này.
        </p>
      ) : null}
      {charges.data && collectable.length > 0 ? (
        <ParkingChargeTable
          items={collectable}
          actionLabel="Thêm vào phiếu"
          action={(charge) => (
            <Button
              size="sm"
              variant="secondary"
              isDisabled={selectedIds.has(charge.id)}
              aria-label={`Thêm ${charge.apartmentCode} ${charge.plateNumber}`}
              onPress={() => onAdd(charge)}
            >
              {selectedIds.has(charge.id) ? 'Đã thêm' : 'Thêm'}
            </Button>
          )}
        />
      ) : null}
      {charges.data ? (
        <PageNav
          page={charges.data.page}
          totalPages={charges.data.totalPages}
          totalElements={charges.data.totalElements}
          noun="khoản phí"
          onPrevious={() => setPage((current) => Math.max(current - 1, 0))}
          onNext={() => setPage((current) => current + 1)}
        />
      ) : null}
    </div>
  )
}
