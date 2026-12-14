import { Chip, Table } from '@heroui/react'
import { FEE_CODE_LABELS } from '@/features/fee-rate/format'
import { formatVnd } from '@/lib/format/currency'
import { formatMonth } from '@/lib/format/date'
import { formatArea } from '@/lib/format/number'
import { LIFECYCLE_LABELS, PAYMENT_STATUS_COLORS, PAYMENT_STATUS_LABELS } from '../format'
import type { MandatoryCharge } from '../types/billing'

interface ChargeTableProps {
  items: MandatoryCharge[]
  /** Optional per-row action cell (for example "add to receipt"). */
  action?: (charge: MandatoryCharge) => React.ReactNode
  actionLabel?: string
}

export function ChargeTable({ items, action, actionLabel = 'Thao tác' }: ChargeTableProps) {
  return (
    <Table>
      <Table.ScrollContainer>
        <Table.Content aria-label="Danh sách khoản phí bắt buộc">
          <Table.Header>
            <Table.Column isRowHeader>Căn hộ</Table.Column>
            <Table.Column>Tháng</Table.Column>
            <Table.Column>Loại phí</Table.Column>
            <Table.Column>Diện tích</Table.Column>
            <Table.Column>Phải thu</Table.Column>
            <Table.Column>Đã thu</Table.Column>
            <Table.Column>Còn lại</Table.Column>
            <Table.Column>Trạng thái</Table.Column>
            {action ? (
              <Table.Column>{actionLabel}</Table.Column>
            ) : (
              <Table.Column>Hiệu lực</Table.Column>
            )}
          </Table.Header>
          <Table.Body>
            {items.map((charge) => (
              <Table.Row key={charge.id} id={charge.id}>
                <Table.Cell>{charge.apartmentCode}</Table.Cell>
                <Table.Cell>{formatMonth(charge.billingMonth)}</Table.Cell>
                <Table.Cell>{FEE_CODE_LABELS[charge.feeCode]}</Table.Cell>
                <Table.Cell>{formatArea(charge.areaSquareMeters)}</Table.Cell>
                <Table.Cell>{formatVnd(charge.amountDue)}</Table.Cell>
                <Table.Cell>{formatVnd(charge.paidAmount)}</Table.Cell>
                <Table.Cell>{formatVnd(charge.outstandingAmount)}</Table.Cell>
                <Table.Cell>
                  <Chip
                    size="sm"
                    variant="soft"
                    color={PAYMENT_STATUS_COLORS[charge.paymentStatus]}
                  >
                    <Chip.Label>{PAYMENT_STATUS_LABELS[charge.paymentStatus]}</Chip.Label>
                  </Chip>
                </Table.Cell>
                <Table.Cell>
                  {action ? action(charge) : LIFECYCLE_LABELS[charge.lifecycleStatus]}
                </Table.Cell>
              </Table.Row>
            ))}
          </Table.Body>
        </Table.Content>
      </Table.ScrollContainer>
    </Table>
  )
}
