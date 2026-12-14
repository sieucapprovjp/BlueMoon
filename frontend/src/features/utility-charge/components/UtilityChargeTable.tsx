import { Chip, Table } from '@heroui/react'
import {
  LIFECYCLE_LABELS,
  PAYMENT_STATUS_COLORS,
  PAYMENT_STATUS_LABELS,
} from '@/features/billing/format'
import { formatVnd } from '@/lib/format/currency'
import { formatDate, formatMonth } from '@/lib/format/date'
import { UTILITY_TYPE_LABELS } from '../format'
import type { UtilityCharge } from '../types/utilityCharge'

interface UtilityChargeTableProps {
  items: UtilityCharge[]
  /** Optional per-row action cell, such as "add to receipt". */
  action?: (charge: UtilityCharge) => React.ReactNode
  actionLabel?: string
}

export function UtilityChargeTable({
  items,
  action,
  actionLabel = 'Thao tác',
}: UtilityChargeTableProps) {
  return (
    <Table>
      <Table.ScrollContainer>
        <Table.Content aria-label="Danh sách phí tiện ích">
          <Table.Header>
            <Table.Column isRowHeader>Căn hộ</Table.Column>
            <Table.Column>Loại</Table.Column>
            <Table.Column>Tháng</Table.Column>
            <Table.Column>Nhà cung cấp</Table.Column>
            <Table.Column>Phải thu</Table.Column>
            <Table.Column>Đã thu</Table.Column>
            <Table.Column>Còn lại</Table.Column>
            <Table.Column>Hạn nộp</Table.Column>
            <Table.Column>Trạng thái</Table.Column>
            {action ? <Table.Column>{actionLabel}</Table.Column> : null}
          </Table.Header>
          <Table.Body>
            {items.map((charge) => (
              <Table.Row key={charge.id} id={charge.id}>
                <Table.Cell>{charge.apartmentCode}</Table.Cell>
                <Table.Cell>{UTILITY_TYPE_LABELS[charge.utilityType]}</Table.Cell>
                <Table.Cell>{formatMonth(charge.serviceMonth)}</Table.Cell>
                <Table.Cell>{charge.provider}</Table.Cell>
                <Table.Cell>{formatVnd(charge.amountDue)}</Table.Cell>
                <Table.Cell>{formatVnd(charge.paidAmount)}</Table.Cell>
                <Table.Cell>{formatVnd(charge.outstandingAmount)}</Table.Cell>
                <Table.Cell>{formatDate(charge.dueDate)}</Table.Cell>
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
                </Table.Cell>
                {action ? <Table.Cell>{action(charge)}</Table.Cell> : null}
              </Table.Row>
            ))}
          </Table.Body>
        </Table.Content>
      </Table.ScrollContainer>
    </Table>
  )
}
