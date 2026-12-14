import { Button, Chip, Table, Toast } from '@heroui/react'
import {
  LIFECYCLE_LABELS,
  PAYMENT_STATUS_COLORS,
  PAYMENT_STATUS_LABELS,
} from '@/features/billing/format'
import { ReasonDialog } from '@/components/ui/ReasonDialog'
import { toApiError } from '@/lib/api/errors'
import { formatVnd } from '@/lib/format/currency'
import { formatMonth } from '@/lib/format/date'
import { PARKING_FEE_LABELS } from '../format'
import { useReplaceParkingCharge, useVoidParkingCharge } from '../queries/parkingFeeQueries'
import type { ParkingCharge } from '../types/parkingFee'

function ChargeActions({ charge }: { charge: ParkingCharge }) {
  const voidCharge = useVoidParkingCharge(charge.id)
  const replace = useReplaceParkingCharge(charge.id)

  if (charge.lifecycleStatus === 'VOID') {
    return (
      <Button
        size="sm"
        variant="secondary"
        aria-label={`Tạo lại khoản phí xe ${charge.plateNumber}`}
        isDisabled={replace.isPending}
        onPress={() =>
          replace.mutate(undefined, {
            onSuccess: () => Toast.toast.success('Đã tạo lại khoản phí gửi xe.'),
            onError: (failure) => Toast.toast.danger(toApiError(failure).message),
          })
        }
      >
        Tạo lại
      </Button>
    )
  }
  return (
    <ReasonDialog
      triggerLabel="Hủy"
      triggerAriaLabel={`Hủy khoản phí xe ${charge.plateNumber}`}
      heading={`Hủy khoản phí gửi xe ${charge.plateNumber}?`}
      description="Khoản phí được giữ trong lịch sử nhưng không còn phải thu. Khoản đã có phiếu thu chưa hoàn tác thì phải hoàn tác phiếu trước."
      confirmLabel="Hủy khoản phí"
      successMessage="Đã hủy khoản phí gửi xe."
      onConfirm={(reason) => voidCharge.mutateAsync(reason)}
    />
  )
}

interface ParkingChargeTableProps {
  items: ParkingCharge[]
  /** Optional per-row action cell (for example "add to receipt"); replaces the default actions. */
  action?: (charge: ParkingCharge) => React.ReactNode
  actionLabel?: string
}

export function ParkingChargeTable({
  items,
  action,
  actionLabel = 'Thao tác',
}: ParkingChargeTableProps) {
  return (
    <Table>
      <Table.ScrollContainer>
        <Table.Content aria-label="Danh sách phí gửi xe">
          <Table.Header>
            <Table.Column isRowHeader>Căn hộ</Table.Column>
            <Table.Column>Biển số</Table.Column>
            <Table.Column>Tháng</Table.Column>
            <Table.Column>Loại xe</Table.Column>
            <Table.Column>Phải thu</Table.Column>
            <Table.Column>Đã thu</Table.Column>
            <Table.Column>Còn lại</Table.Column>
            <Table.Column>Trạng thái</Table.Column>
            <Table.Column>{actionLabel}</Table.Column>
          </Table.Header>
          <Table.Body>
            {items.map((charge) => (
              <Table.Row key={charge.id} id={charge.id}>
                <Table.Cell>{charge.apartmentCode}</Table.Cell>
                <Table.Cell>{charge.plateNumber}</Table.Cell>
                <Table.Cell>{formatMonth(charge.billingMonth)}</Table.Cell>
                <Table.Cell>{PARKING_FEE_LABELS[charge.feeCode]}</Table.Cell>
                <Table.Cell>{formatVnd(charge.amountDue)}</Table.Cell>
                <Table.Cell>{formatVnd(charge.paidAmount)}</Table.Cell>
                <Table.Cell>{formatVnd(charge.outstandingAmount)}</Table.Cell>
                <Table.Cell>
                  {charge.lifecycleStatus === 'VOID' ? (
                    <Chip size="sm" variant="soft" color="default">
                      <Chip.Label>{LIFECYCLE_LABELS.VOID}</Chip.Label>
                    </Chip>
                  ) : (
                    <Chip
                      size="sm"
                      variant="soft"
                      color={PAYMENT_STATUS_COLORS[charge.paymentStatus]}
                    >
                      <Chip.Label>{PAYMENT_STATUS_LABELS[charge.paymentStatus]}</Chip.Label>
                    </Chip>
                  )}
                  {charge.replacesChargeId ? (
                    <p className="text-default-500 mt-1 text-xs">Thay thế khoản đã hủy</p>
                  ) : null}
                </Table.Cell>
                <Table.Cell>
                  {action ? action(charge) : <ChargeActions charge={charge} />}
                </Table.Cell>
              </Table.Row>
            ))}
          </Table.Body>
        </Table.Content>
      </Table.ScrollContainer>
    </Table>
  )
}
