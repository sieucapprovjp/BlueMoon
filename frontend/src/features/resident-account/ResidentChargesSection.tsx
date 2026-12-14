import { Alert, Button, Skeleton, Table } from '@heroui/react'
import { toApiError } from '@/lib/api/errors'
import { formatMonth } from '@/lib/format/date'
import type { ResidentChargeItem } from './types'
import { useResidentCharges } from './useResidentCharges'

const money = new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' })

const statusNames = {
  PAID: 'Đã thu đủ',
  OVERDUE: 'Quá hạn',
  PARTIALLY_PAID: 'Đã thu một phần',
  UNPAID: 'Chưa thu',
} as const

const vehicleNames = { MOTORCYCLE: 'Xe máy', CAR: 'Ô tô' } as const
const utilityNames = { ELECTRICITY: 'Điện', WATER: 'Nước', INTERNET: 'Internet' } as const

function ChargeTable(props: {
  label: string
  empty: string
  subjectHeader: string
  items: ResidentChargeItem[]
  subject: (item: ResidentChargeItem) => string
}) {
  return (
    <div className="flex flex-col gap-2">
      <Table>
        <Table.ScrollContainer>
          <Table.Content aria-label={props.label}>
            <Table.Header>
              <Table.Column isRowHeader>Kỳ</Table.Column>
              <Table.Column>Căn hộ</Table.Column>
              <Table.Column>{props.subjectHeader}</Table.Column>
              <Table.Column>Phải thu</Table.Column>
              <Table.Column>Đã thu</Table.Column>
              <Table.Column>Còn lại</Table.Column>
              <Table.Column>Trạng thái</Table.Column>
            </Table.Header>
            <Table.Body>
              {props.items.map((item, index) => (
                <Table.Row key={`${item.serviceMonth}-${props.subject(item)}-${index}`}>
                  <Table.Cell>{formatMonth(item.serviceMonth)}</Table.Cell>
                  <Table.Cell>{item.apartmentCode}</Table.Cell>
                  <Table.Cell>{props.subject(item)}</Table.Cell>
                  <Table.Cell>{money.format(item.amountDue)}</Table.Cell>
                  <Table.Cell>{money.format(item.amountCollected)}</Table.Cell>
                  <Table.Cell>{money.format(item.outstanding)}</Table.Cell>
                  <Table.Cell>{statusNames[item.paymentStatus]}</Table.Cell>
                </Table.Row>
              ))}
            </Table.Body>
          </Table.Content>
        </Table.ScrollContainer>
      </Table>
      {props.items.length === 0 ? <p className="text-default-500 text-sm">{props.empty}</p> : null}
    </div>
  )
}

/** Read-only parking and utility charges of the household's apartment (informational). */
export function ResidentChargesSection() {
  const query = useResidentCharges()
  if (query.isPending) return <Skeleton className="h-40 w-full rounded-md" />
  if (query.error || !query.data) {
    const error = toApiError(query.error)
    return (
      <Alert status="danger">
        <Alert.Content>
          <Alert.Title>Không tải được phí gửi xe và tiện ích</Alert.Title>
          <Alert.Description>{error.message}</Alert.Description>
        </Alert.Content>
        <Button size="sm" variant="secondary" onPress={() => query.refetch()}>
          Thử lại
        </Button>
      </Alert>
    )
  }
  const { parkingCharges, utilityCharges } = query.data
  return (
    <>
      <section className="flex flex-col gap-3">
        <div>
          <h2 className="text-lg font-semibold">Phí gửi xe của căn hộ</h2>
          <p className="text-default-500 text-sm">
            Thông tin tham khảo; nghĩa vụ thanh toán thuộc về chủ sở hữu căn hộ.
          </p>
        </div>
        <ChargeTable
          label="Phí gửi xe của căn hộ"
          empty="Chưa có phí gửi xe cho căn hộ."
          subjectHeader="Xe"
          items={parkingCharges}
          subject={(item) =>
            `${item.plateNumber ?? ''} · ${item.vehicleType ? vehicleNames[item.vehicleType] : ''}`
          }
        />
      </section>
      <section className="flex flex-col gap-3">
        <div>
          <h2 className="text-lg font-semibold">Điện, nước, Internet của căn hộ</h2>
          <p className="text-default-500 text-sm">
            Thông tin tham khảo; nghĩa vụ thanh toán thuộc về chủ sở hữu căn hộ.
          </p>
        </div>
        <ChargeTable
          label="Điện, nước, Internet của căn hộ"
          empty="Chưa có khoản tiện ích cho căn hộ."
          subjectHeader="Dịch vụ"
          items={utilityCharges}
          subject={(item) =>
            `${item.utilityType ? utilityNames[item.utilityType] : ''} · ${item.provider ?? ''}`
          }
        />
      </section>
    </>
  )
}
