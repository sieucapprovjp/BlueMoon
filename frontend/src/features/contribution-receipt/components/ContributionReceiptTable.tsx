import { Chip, Table } from '@heroui/react'
import { ReverseReceiptDialog } from '@/features/payment-receipt/components/ReverseReceiptDialog'
import { METHOD_LABELS, RECEIPT_STATUS_LABELS } from '@/features/payment-receipt/format'
import { formatVnd } from '@/lib/format/currency'
import { formatDateTime } from '@/lib/format/date'
import { useReverseContributionReceipt } from '../queries/contributionReceiptQueries'
import type { ContributionReceipt } from '../types/contributionReceipt'

function ReverseAction({ receipt }: { receipt: ContributionReceipt }) {
  const reverse = useReverseContributionReceipt(receipt.id)
  return (
    <ReverseReceiptDialog
      receiptNumber={receipt.receiptNumber}
      onReverse={(reason) => reverse.mutateAsync({ reason })}
    />
  )
}

export function ContributionReceiptTable({ items }: { items: ContributionReceipt[] }) {
  return (
    <Table>
      <Table.ScrollContainer>
        <Table.Content aria-label="Danh sách phiếu đóng góp">
          <Table.Header>
            <Table.Column isRowHeader>Số phiếu</Table.Column>
            <Table.Column>Ngày thu</Table.Column>
            <Table.Column>Đợt ủng hộ</Table.Column>
            <Table.Column>Căn hộ</Table.Column>
            <Table.Column>Người nộp</Table.Column>
            <Table.Column>Hình thức</Table.Column>
            <Table.Column>Số tiền</Table.Column>
            <Table.Column>Trạng thái</Table.Column>
            <Table.Column>Thao tác</Table.Column>
          </Table.Header>
          <Table.Body>
            {items.map((receipt) => (
              <Table.Row key={receipt.id} id={receipt.id}>
                <Table.Cell>{receipt.receiptNumber}</Table.Cell>
                <Table.Cell>{formatDateTime(receipt.paidAt)}</Table.Cell>
                <Table.Cell>{receipt.campaignName}</Table.Cell>
                <Table.Cell>{receipt.apartmentCode}</Table.Cell>
                <Table.Cell>{receipt.payerName}</Table.Cell>
                <Table.Cell>
                  {METHOD_LABELS[receipt.paymentMethod]}
                  {receipt.paymentReference ? ` · ${receipt.paymentReference}` : ''}
                </Table.Cell>
                <Table.Cell>{formatVnd(receipt.amount)}</Table.Cell>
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
