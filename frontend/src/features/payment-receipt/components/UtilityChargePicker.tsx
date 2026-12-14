import { Button, FieldError, Input, Label, TextField } from '@heroui/react'
import { useState } from 'react'
import { isFirstOfMonth } from '@/features/fee-rate/validation'
import { UtilityChargeTable } from '@/features/utility-charge/components/UtilityChargeTable'
import { useUtilityCharges } from '@/features/utility-charge/queries/utilityChargeQueries'
import type { UtilityCharge } from '@/features/utility-charge/types/utilityCharge'
import { UTILITY_TYPE_LABELS } from '@/features/utility-charge/format'
import { PageNav } from '@/components/ui/PageNav'
import { ErrorBanner, LoadingRows } from '@/components/ui/QueryState'
import { toApiError } from '@/lib/api/errors'

interface UtilityChargePickerProps {
  initialMonth?: string
  selectedIds: Set<string>
  onAdd: (charge: UtilityCharge) => void
}

const PAGE_SIZE = 10

/** Lists collectable utility charges of one service month and adds them as receipt lines. */
export function UtilityChargePicker({
  initialMonth = '',
  selectedIds,
  onAdd,
}: UtilityChargePickerProps) {
  const [month, setMonth] = useState(initialMonth)
  const [page, setPage] = useState(0)
  const monthError = month && !isFirstOfMonth(month) ? 'Chọn ngày đầu tiên của tháng.' : undefined
  const enabled = Boolean(month) && !monthError
  const charges = useUtilityCharges(
    { page, size: PAGE_SIZE, sort: 'serviceMonth,desc', serviceMonth: month, status: 'ACTIVE' },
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
        <Label>Tháng dịch vụ tiện ích (ngày đầu tháng)</Label>
        <Input />
        <FieldError>{monthError}</FieldError>
      </TextField>

      {!enabled ? (
        <p className="text-default-500 text-sm">Chọn tháng để xem phí tiện ích còn phải thu.</p>
      ) : null}
      {enabled && charges.isPending ? <LoadingRows label="Đang tải phí tiện ích" /> : null}
      {charges.error ? (
        <ErrorBanner
          title="Không tải được phí tiện ích"
          error={toApiError(charges.error)}
          onRetry={() => void charges.refetch()}
        />
      ) : null}
      {charges.data && collectable.length === 0 ? (
        <p className="text-default-500 text-sm">
          Không còn phí tiện ích nào cần thu trong trang này.
        </p>
      ) : null}
      {charges.data && collectable.length > 0 ? (
        <UtilityChargeTable
          items={collectable}
          actionLabel="Thêm vào phiếu"
          action={(charge) => (
            <Button
              size="sm"
              variant="secondary"
              isDisabled={selectedIds.has(charge.id)}
              aria-label={`Thêm ${charge.apartmentCode} ${UTILITY_TYPE_LABELS[charge.utilityType]}`}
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
