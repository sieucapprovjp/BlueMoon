import { Button, FieldError, Input, Label, TextField } from '@heroui/react'
import { useState } from 'react'
import { ChargeTable } from '@/features/billing/components/ChargeTable'
import { useMandatoryCharges } from '@/features/billing/queries/billingQueries'
import type { MandatoryCharge } from '@/features/billing/types/billing'
import { isFirstOfMonth } from '@/features/fee-rate/validation'
import { toApiError } from '@/lib/api/errors'
import { PageNav } from '@/components/ui/PageNav'
import { ErrorBanner, LoadingRows } from '@/components/ui/QueryState'

interface ChargePickerProps {
  initialMonth?: string
  /** Charge ids that are already lines of the receipt. */
  selectedIds: Set<string>
  onAdd: (charge: MandatoryCharge) => void
}

const PAGE_SIZE = 10

/** Lists collectable (active, still outstanding) charges of one month and adds them as receipt lines. */
export function ChargePicker({ initialMonth = '', selectedIds, onAdd }: ChargePickerProps) {
  const [month, setMonth] = useState(initialMonth)
  const [page, setPage] = useState(0)
  const monthError = month && !isFirstOfMonth(month) ? 'Chọn ngày đầu tiên của tháng.' : undefined
  const enabled = Boolean(month) && !monthError

  // Fully paid charges are excluded server-side by filtering each unpaid state.
  const charges = useMandatoryCharges(
    { page, size: PAGE_SIZE, sort: 'apartmentCode,asc', billingMonth: month, status: 'ACTIVE' },
    enabled,
  )
  const collectable = (charges.data?.items ?? []).filter((charge) => charge.outstandingAmount > 0)

  return (
    <section className="flex flex-col gap-4 rounded-xl border border-default p-4">
      <h2 className="text-lg font-medium">Chọn khoản phí cần thu</h2>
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
        <Label>Tháng thu phí (ngày đầu tháng)</Label>
        <Input />
        <FieldError>{monthError}</FieldError>
      </TextField>

      {!enabled ? (
        <p className="text-default-500 text-sm">Chọn tháng để xem các khoản phí còn phải thu.</p>
      ) : null}
      {enabled && charges.isPending ? <LoadingRows label="Đang tải khoản phí" /> : null}
      {charges.error ? (
        <ErrorBanner
          title="Không tải được khoản phí"
          error={toApiError(charges.error)}
          onRetry={() => void charges.refetch()}
        />
      ) : null}
      {charges.data && collectable.length === 0 ? (
        <p className="text-default-500 text-sm">Không còn khoản phí nào cần thu trong trang này.</p>
      ) : null}
      {charges.data && collectable.length > 0 ? (
        <ChargeTable
          items={collectable}
          actionLabel="Thêm vào phiếu"
          action={(charge) => (
            <Button
              size="sm"
              variant="secondary"
              isDisabled={selectedIds.has(charge.id)}
              aria-label={`Thêm ${charge.apartmentCode} ${charge.feeCode}`}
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
    </section>
  )
}
