import { Table } from '@heroui/react'
import { formatVnd } from '@/lib/format/currency'
import { formatDate, formatMonth } from '@/lib/format/date'
import type { BillingCycle } from '../types/billing'

export function CycleTable({ items }: { items: BillingCycle[] }) {
  return (
    <Table>
      <Table.ScrollContainer>
        <Table.Content aria-label="Danh sách kỳ thu phí">
          <Table.Header>
            <Table.Column isRowHeader>Tháng</Table.Column>
            <Table.Column>Hạn nộp</Table.Column>
            <Table.Column>Số khoản phí</Table.Column>
            <Table.Column>Tổng phải thu</Table.Column>
            <Table.Column>Chốt lúc</Table.Column>
          </Table.Header>
          <Table.Body>
            {items.map((cycle) => (
              <Table.Row key={cycle.id} id={cycle.id}>
                <Table.Cell>{formatMonth(cycle.billingMonth)}</Table.Cell>
                <Table.Cell>{formatDate(cycle.dueDate)}</Table.Cell>
                <Table.Cell>{cycle.chargeCount}</Table.Cell>
                <Table.Cell>{formatVnd(cycle.totalAmountDue)}</Table.Cell>
                <Table.Cell>{new Date(cycle.confirmedAt).toLocaleString('vi-VN')}</Table.Cell>
              </Table.Row>
            ))}
          </Table.Body>
        </Table.Content>
      </Table.ScrollContainer>
    </Table>
  )
}
