import { Chip, Table, buttonVariants } from '@heroui/react'
import { Link } from 'react-router'
import { LIFECYCLE_LABELS } from '@/features/billing/format'
import { ReasonDialog } from '@/components/ui/ReasonDialog'
import { formatVnd } from '@/lib/format/currency'
import { formatDate, formatMonth } from '@/lib/format/date'
import { UTILITY_TYPE_LABELS } from '../format'
import { useVoidUtilityNotice } from '../queries/utilityChargeQueries'
import type { UtilityNotice } from '../types/utilityCharge'

function NoticeActions({ notice }: { notice: UtilityNotice }) {
  const voidNotice = useVoidUtilityNotice(notice.id)
  if (notice.lifecycleStatus === 'VOID') {
    return (
      <Link
        to={`/utility-notices/new?replaces=${notice.id}`}
        aria-label={`Thay thế thông báo ${UTILITY_TYPE_LABELS[notice.utilityType]} ${notice.apartmentCode}`}
        className={buttonVariants({ variant: 'secondary', size: 'sm' })}
      >
        Thay thế
      </Link>
    )
  }
  return (
    <ReasonDialog
      triggerLabel="Hủy"
      triggerAriaLabel={`Hủy thông báo ${UTILITY_TYPE_LABELS[notice.utilityType]} ${notice.apartmentCode}`}
      heading="Hủy thông báo tiện ích này?"
      description="Khoản phí tiện ích đi kèm cũng bị hủy. Nếu đã có phiếu thu chưa hoàn tác thì phải hoàn tác phiếu trước. Sau khi hủy có thể ghi thông báo thay thế."
      confirmLabel="Hủy thông báo"
      successMessage="Đã hủy thông báo tiện ích."
      onConfirm={(reason) => voidNotice.mutateAsync(reason)}
    />
  )
}

export function UtilityNoticeTable({ items }: { items: UtilityNotice[] }) {
  return (
    <Table>
      <Table.ScrollContainer>
        <Table.Content aria-label="Danh sách thông báo tiện ích">
          <Table.Header>
            <Table.Column isRowHeader>Căn hộ</Table.Column>
            <Table.Column>Loại</Table.Column>
            <Table.Column>Tháng</Table.Column>
            <Table.Column>Nhà cung cấp</Table.Column>
            <Table.Column>Chỉ số</Table.Column>
            <Table.Column>Số tiền</Table.Column>
            <Table.Column>Hạn nộp</Table.Column>
            <Table.Column>Hiệu lực</Table.Column>
            <Table.Column>Thao tác</Table.Column>
          </Table.Header>
          <Table.Body>
            {items.map((notice) => (
              <Table.Row key={notice.id} id={notice.id}>
                <Table.Cell>{notice.apartmentCode}</Table.Cell>
                <Table.Cell>{UTILITY_TYPE_LABELS[notice.utilityType]}</Table.Cell>
                <Table.Cell>{formatMonth(notice.serviceMonth)}</Table.Cell>
                <Table.Cell>
                  {notice.provider}
                  {notice.providerReference ? (
                    <span className="text-default-500 block text-xs">
                      Mã: {notice.providerReference}
                    </span>
                  ) : null}
                </Table.Cell>
                <Table.Cell>
                  {notice.readingFrom !== undefined && notice.readingTo !== undefined
                    ? `${notice.readingFrom} → ${notice.readingTo}`
                    : '—'}
                </Table.Cell>
                <Table.Cell>{formatVnd(notice.amountVnd)}</Table.Cell>
                <Table.Cell>{formatDate(notice.dueDate)}</Table.Cell>
                <Table.Cell>
                  <Chip
                    size="sm"
                    variant="soft"
                    color={notice.lifecycleStatus === 'ACTIVE' ? 'success' : 'default'}
                  >
                    <Chip.Label>{LIFECYCLE_LABELS[notice.lifecycleStatus]}</Chip.Label>
                  </Chip>
                  {notice.replacesNoticeId ? (
                    <p className="text-default-500 mt-1 text-xs">Thay thế thông báo đã hủy</p>
                  ) : null}
                </Table.Cell>
                <Table.Cell>
                  <NoticeActions notice={notice} />
                </Table.Cell>
              </Table.Row>
            ))}
          </Table.Body>
        </Table.Content>
      </Table.ScrollContainer>
    </Table>
  )
}
