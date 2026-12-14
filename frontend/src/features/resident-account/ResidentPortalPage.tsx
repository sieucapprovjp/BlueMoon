import { Alert, Button, Skeleton, Table } from '@heroui/react'
import { toApiError } from '@/lib/api/errors'
import { formatDateTime } from '@/lib/format/date'
import { PARKING_FEE_LABELS } from '@/features/parking-fee/format'
import { UTILITY_TYPE_LABELS } from '@/features/utility-charge/format'
import { useResidentPortal } from './useResidentPortal'

const money = new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' })

const feeNames = {
  SERVICE_FEE: 'Phí dịch vụ',
  MANAGEMENT_FEE: 'Phí quản lý',
} as const

const settlementNames = {
  PAID: 'Đã thu đủ',
  OVERDUE: 'Quá hạn',
  PARTIALLY_PAID: 'Đã thu một phần',
  UNPAID: 'Chưa thu',
} as const

export function ResidentPortalPage() {
  const query = useResidentPortal()
  if (query.isPending) {
    return (
      <>
        <Skeleton className="h-24 w-full rounded-md" />
        <Skeleton className="h-64 w-full rounded-md" />
      </>
    )
  }
  if (query.error || !query.data) {
    const error = toApiError(query.error)
    return (
      <Alert status="danger">
        <Alert.Content>
          <Alert.Title>Không tải được thông tin hộ gia đình</Alert.Title>
          <Alert.Description>{error.message}</Alert.Description>
        </Alert.Content>
        <Button size="sm" variant="secondary" onPress={() => query.refetch()}>
          Thử lại
        </Button>
      </Alert>
    )
  }

  const portal = query.data
  return (
    <>
      <section className="rounded-xl border border-default p-5">
        <h1 className="text-2xl font-semibold">Hộ gia đình của {portal.representativeName}</h1>
        <p className="text-default-500 mt-1">
          Căn hộ: {portal.apartmentCode ?? 'Chưa gán'} · {portal.members.length} thành viên
        </p>
      </section>

      <section className="flex flex-col gap-3">
        <h2 className="text-lg font-semibold">Thành viên hiện tại</h2>
        <Table>
          <Table.ScrollContainer>
            <Table.Content aria-label="Thành viên trong hộ gia đình">
              <Table.Header>
                <Table.Column isRowHeader>Họ tên</Table.Column>
                <Table.Column>Vai trò</Table.Column>
              </Table.Header>
              <Table.Body>
                {portal.members.map((member) => (
                  <Table.Row key={member.id} id={member.id}>
                    <Table.Cell>{member.fullName}</Table.Cell>
                    <Table.Cell>{member.currentHead ? 'Chủ hộ đại diện' : 'Thành viên'}</Table.Cell>
                  </Table.Row>
                ))}
              </Table.Body>
            </Table.Content>
          </Table.ScrollContainer>
        </Table>
      </section>

      <section className="flex flex-col gap-3">
        <div>
          <h2 className="text-lg font-semibold">Phí của căn hộ</h2>
          <p className="text-default-500 text-sm">
            Thông tin tham khảo; nghĩa vụ thanh toán phí bắt buộc thuộc về chủ sở hữu căn hộ.
          </p>
        </div>
        <Table>
          <Table.ScrollContainer>
            <Table.Content aria-label="Thông tin phí căn hộ">
              <Table.Header>
                <Table.Column isRowHeader>Kỳ</Table.Column>
                <Table.Column>Loại phí</Table.Column>
                <Table.Column>Phải thu</Table.Column>
                <Table.Column>Đã thu</Table.Column>
                <Table.Column>Còn lại</Table.Column>
                <Table.Column>Trạng thái</Table.Column>
              </Table.Header>
              <Table.Body>
                {portal.mandatoryFees.map((fee) => (
                  <Table.Row key={`${fee.billingMonth}-${fee.feeCode}`}>
                    <Table.Cell>{fee.billingMonth}</Table.Cell>
                    <Table.Cell>{feeNames[fee.feeCode]}</Table.Cell>
                    <Table.Cell>{money.format(fee.amountDue)}</Table.Cell>
                    <Table.Cell>{money.format(fee.amountCollected)}</Table.Cell>
                    <Table.Cell>{money.format(fee.outstanding)}</Table.Cell>
                    <Table.Cell>{settlementNames[fee.settlementStatus]}</Table.Cell>
                  </Table.Row>
                ))}
              </Table.Body>
            </Table.Content>
          </Table.ScrollContainer>
        </Table>
        {portal.mandatoryFees.length === 0 ? (
          <p className="text-default-500 text-sm">Chưa có dữ liệu phí cho căn hộ.</p>
        ) : null}
      </section>

      <section className="flex flex-col gap-3">
        <h2 className="text-lg font-semibold">Phí gửi xe</h2>
        <Table>
          <Table.ScrollContainer>
            <Table.Content aria-label="Phí gửi xe của căn hộ">
              <Table.Header>
                <Table.Column isRowHeader>Kỳ</Table.Column>
                <Table.Column>Biển số</Table.Column>
                <Table.Column>Loại xe</Table.Column>
                <Table.Column>Phải thu</Table.Column>
                <Table.Column>Đã thu</Table.Column>
                <Table.Column>Còn lại</Table.Column>
                <Table.Column>Trạng thái</Table.Column>
              </Table.Header>
              <Table.Body>
                {portal.parkingCharges.map((charge) => (
                  <Table.Row key={`${charge.billingMonth}-${charge.plateNumber}`}>
                    <Table.Cell>{charge.billingMonth}</Table.Cell>
                    <Table.Cell>{charge.plateNumber}</Table.Cell>
                    <Table.Cell>{PARKING_FEE_LABELS[charge.feeCode]}</Table.Cell>
                    <Table.Cell>{money.format(charge.amountDue)}</Table.Cell>
                    <Table.Cell>{money.format(charge.amountCollected)}</Table.Cell>
                    <Table.Cell>{money.format(charge.outstanding)}</Table.Cell>
                    <Table.Cell>{settlementNames[charge.settlementStatus]}</Table.Cell>
                  </Table.Row>
                ))}
              </Table.Body>
            </Table.Content>
          </Table.ScrollContainer>
        </Table>
        {portal.parkingCharges.length === 0 ? (
          <p className="text-default-500 text-sm">Chưa có phí gửi xe cho căn hộ.</p>
        ) : null}
      </section>

      <section className="flex flex-col gap-3">
        <h2 className="text-lg font-semibold">Phí tiện ích</h2>
        <Table>
          <Table.ScrollContainer>
            <Table.Content aria-label="Phí tiện ích của căn hộ">
              <Table.Header>
                <Table.Column isRowHeader>Kỳ</Table.Column>
                <Table.Column>Loại</Table.Column>
                <Table.Column>Nhà cung cấp</Table.Column>
                <Table.Column>Phải thu</Table.Column>
                <Table.Column>Đã thu</Table.Column>
                <Table.Column>Còn lại</Table.Column>
                <Table.Column>Trạng thái</Table.Column>
              </Table.Header>
              <Table.Body>
                {portal.utilityCharges.map((charge) => (
                  <Table.Row
                    key={`${charge.serviceMonth}-${charge.utilityType}-${charge.provider}`}
                  >
                    <Table.Cell>{charge.serviceMonth}</Table.Cell>
                    <Table.Cell>{UTILITY_TYPE_LABELS[charge.utilityType]}</Table.Cell>
                    <Table.Cell>{charge.provider}</Table.Cell>
                    <Table.Cell>{money.format(charge.amountDue)}</Table.Cell>
                    <Table.Cell>{money.format(charge.amountCollected)}</Table.Cell>
                    <Table.Cell>{money.format(charge.outstanding)}</Table.Cell>
                    <Table.Cell>{settlementNames[charge.settlementStatus]}</Table.Cell>
                  </Table.Row>
                ))}
              </Table.Body>
            </Table.Content>
          </Table.ScrollContainer>
        </Table>
        {portal.utilityCharges.length === 0 ? (
          <p className="text-default-500 text-sm">Chưa có phí tiện ích cho căn hộ.</p>
        ) : null}
      </section>

      <section className="flex flex-col gap-3">
        <h2 className="text-lg font-semibold">Các khoản đóng góp của hộ</h2>
        <Table>
          <Table.ScrollContainer>
            <Table.Content aria-label="Lịch sử đóng góp của hộ">
              <Table.Header>
                <Table.Column isRowHeader>Mã phiếu</Table.Column>
                <Table.Column>Đợt ủng hộ</Table.Column>
                <Table.Column>Số tiền</Table.Column>
                <Table.Column>Ngày nộp</Table.Column>
              </Table.Header>
              <Table.Body>
                {portal.contributions.map((receipt) => (
                  <Table.Row key={receipt.receiptNumber}>
                    <Table.Cell>{receipt.receiptNumber}</Table.Cell>
                    <Table.Cell>{receipt.campaignName}</Table.Cell>
                    <Table.Cell>{money.format(receipt.amount)}</Table.Cell>
                    <Table.Cell>{formatDateTime(receipt.paidAt)}</Table.Cell>
                  </Table.Row>
                ))}
              </Table.Body>
            </Table.Content>
          </Table.ScrollContainer>
        </Table>
        {portal.contributions.length === 0 ? (
          <p className="text-default-500 text-sm">Hộ chưa có phiếu đóng góp.</p>
        ) : null}
      </section>
    </>
  )
}
