import { Chip, Table } from '@heroui/react'
import { FEE_CODE_LABELS } from '@/features/fee-rate/format'
import { formatVnd } from '@/lib/format/currency'
import { formatDateTime, formatMonth } from '@/lib/format/date'
import { METHOD_LABELS, RECEIPT_STATUS_LABELS } from '../format'
import { useReversePaymentReceipt } from '../queries/paymentReceiptQueries'
import type { PaymentReceipt } from '../types/paymentReceipt'
import { ReverseReceiptDialog } from './ReverseReceiptDialog'

function ReverseAction({ receipt }: { receipt: PaymentReceipt }) {
  const reverse = useReversePaymentReceipt(receipt.id)
  return (
    <ReverseReceiptDialog
      receiptNumber={receipt.receiptNumber}
      onReverse={(reason) => reverse.mutateAsync({ reason })}
    />
  )
}

export function PaymentReceiptTable({ items }: { items: PaymentReceipt[] }) {
  return (
    <Table>
      <Table.ScrollContainer>
        <Table.Content aria-label="Danh sách phiếu thu phí bắt buộc">
          <Table.Header>
            <Table.Column isRowHeader>Số phiếu</Table.Column>
            <Table.Column>Ngày thu</Table.Column>
            <Table.Column>Người nộp</Table.Column>
            <Table.Column>Hình thức</Table.Column>
            <Table.Column>Các khoản</Table.Column>
            <Table.Column>Tổng tiền</Table.Column>
            <Table.Column>Trạng thái</Table.Column>
            <Table.Column>Thao tác</Table.Column>
          </Table.Header>
          <Table.Body>
            {items.map((receipt) => (
              <Table.Row key={receipt.id} id={receipt.id}>
                <Table.Cell>{receipt.receiptNumber}</Table.Cell>
                <Table.Cell>{formatDateTime(receipt.paidAt)}</Table.Cell>
                <Table.Cell>{receipt.payerName}</Table.Cell>
                <Table.Cell>
                  {METHOD_LABELS[receipt.paymentMethod]}
                  {receipt.paymentReference ? ` · ${receipt.paymentReference}` : ''}
                </Table.Cell>
                <Table.Cell>
                  <ul className="flex flex-col gap-1 text-sm">
                    {receipt.allocations.map((line) => (
                      <li key={line.id}>
                        {line.apartmentCode} · {FEE_CODE_LABELS[line.feeCode]}{' '}
                        {formatMonth(line.billingMonth)}: {formatVnd(line.amount)}
                      </li>
                    ))}
                  </ul>
                </Table.Cell>
                <Table.Cell>{formatVnd(receipt.totalAmount)}</Table.Cell>
                <Table.Cell>
                  <Chip
                    size="sm"
                    variant="soft"
                    color={receipt.status === 'REVERSED' ? 'warning' : 'success'}
                  >
                    <Chip.Label>{RECEIPT_STATUS_LABELS[receipt.status]}</Chip.Label>
                  </Chip>
                  {receipt.reversal ? (
                    <p className="text-default-500 mt-1 text-xs">{receipt.reversal.reason}</p>
                  ) : null}
                </Table.Cell>
                <Table.Cell>
                  {receipt.status === 'EFFECTIVE' ? (
                    <ReverseAction receipt={receipt} />
                  ) : (
                    <span className="text-default-500 text-sm">—</span>
                  )}
                </Table.Cell>
              </Table.Row>
            ))}
          </Table.Body>
        </Table.Content>
      </Table.ScrollContainer>
    </Table>
  )
}
