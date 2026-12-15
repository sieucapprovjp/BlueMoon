import {
  Button,
  FieldError,
  Form,
  Input,
  Label,
  ListBox,
  Select,
  Table,
  TextField,
} from '@heroui/react'
import { useState } from 'react'
import { ErrorBanner, LoadingRows } from '@/components/ui/QueryState'
import { isFirstOfMonth } from '@/features/fee-rate/validation'
import { toApiError } from '@/lib/api/errors'
import { formatVnd } from '@/lib/format/currency'
import { formatMonth } from '@/lib/format/date'
import { formatRate } from '@/lib/format/number'
import { useParkingFeeStatistics } from '../queries/statisticsQueries'
import {
  VEHICLE_FEE_CODES,
  vehicleFeeCodeLabel,
  type ParkingFeeStatisticsQuery,
  type VehicleFeeCode,
} from '../types/v2Statistics'

const ALL = 'ALL'
type Filter = { monthFrom: string; monthTo: string; feeCode: VehicleFeeCode | '' }

export function ParkingFeeStatisticsPanel({
  initial,
}: {
  initial: { monthFrom: string; monthTo: string }
}) {
  const [draft, setDraft] = useState<Filter>({ ...initial, feeCode: '' })
  const [applied, setApplied] = useState<Filter>({ ...initial, feeCode: '' })
  const errors = {
    monthFrom: draft.monthFrom && !isFirstOfMonth(draft.monthFrom) ? 'Chọn ngày đầu tháng.' : '',
    monthTo:
      draft.monthTo && !isFirstOfMonth(draft.monthTo)
        ? 'Chọn ngày đầu tháng.'
        : draft.monthFrom && draft.monthTo && draft.monthFrom > draft.monthTo
          ? 'Tháng kết thúc phải sau hoặc bằng tháng bắt đầu.'
          : '',
  }
  const query: ParkingFeeStatisticsQuery = {
    ...(applied.monthFrom ? { monthFrom: applied.monthFrom } : {}),
    ...(applied.monthTo ? { monthTo: applied.monthTo } : {}),
    ...(applied.feeCode ? { feeCode: applied.feeCode } : {}),
  }
  const stats = useParkingFeeStatistics(query)

  return (
    <section className="flex flex-col gap-4" aria-label="Thống kê phí gửi xe">
      <h2 className="text-xl font-semibold">Thu phí gửi xe</h2>
      <Form
        className="flex flex-col gap-4 rounded-xl border border-default p-4"
        onSubmit={(event) => {
          event.preventDefault()
          if (!errors.monthFrom && !errors.monthTo) setApplied(draft)
        }}
      >
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
          <TextField
            type="date"
            value={draft.monthFrom}
            onChange={(monthFrom) => setDraft({ ...draft, monthFrom })}
            isInvalid={Boolean(errors.monthFrom)}
          >
            <Label>Từ tháng</Label>
            <Input />
            <FieldError>{errors.monthFrom}</FieldError>
          </TextField>
          <TextField
            type="date"
            value={draft.monthTo}
            onChange={(monthTo) => setDraft({ ...draft, monthTo })}
            isInvalid={Boolean(errors.monthTo)}
          >
            <Label>Đến tháng</Label>
            <Input />
            <FieldError>{errors.monthTo}</FieldError>
          </TextField>
          <Select
            selectedKey={draft.feeCode || ALL}
            onSelectionChange={(key) =>
              setDraft({
                ...draft,
                feeCode: key === ALL ? '' : (String(key) as VehicleFeeCode),
              })
            }
          >
            <Label>Loại xe</Label>
            <Select.Trigger>
              <Select.Value />
              <Select.Indicator />
            </Select.Trigger>
            <Select.Popover>
              <ListBox>
                <ListBox.Item id={ALL} textValue="Tất cả loại xe">
                  Tất cả loại xe
                </ListBox.Item>
                {VEHICLE_FEE_CODES.map((code) => (
                  <ListBox.Item key={code} id={code} textValue={vehicleFeeCodeLabel[code]}>
                    {vehicleFeeCodeLabel[code]}
                  </ListBox.Item>
                ))}
              </ListBox>
            </Select.Popover>
          </Select>
        </div>
        <Button type="submit" variant="primary" size="sm">
          Xem thống kê
        </Button>
      </Form>
      {stats.isPending ? <LoadingRows label="Đang tải thống kê phí gửi xe" /> : null}
      {stats.error ? (
        <ErrorBanner
          title="Không tải được thống kê phí gửi xe"
          error={toApiError(stats.error)}
          onRetry={() => void stats.refetch()}
        />
      ) : null}
      {stats.data ? (
        <>
          <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
            <Kpi label="Phải thu" value={formatVnd(stats.data.totals.amountDue)} />
            <Kpi label="Đã thu ròng" value={formatVnd(stats.data.totals.netCollected)} />
            <Kpi label="Còn phải thu" value={formatVnd(stats.data.totals.outstanding)} />
            <Kpi label="Tỷ lệ thu" value={formatRate(stats.data.totals.collectionRate)} />
          </div>
          {stats.data.items.length === 0 ? (
            <p className="text-default-500">Không có khoản phí gửi xe trong khoảng đã chọn.</p>
          ) : (
            <Table>
              <Table.ScrollContainer>
                <Table.Content aria-label="Thống kê phí gửi xe theo tháng">
                  <Table.Header>
                    <Table.Column isRowHeader>Tháng</Table.Column>
                    <Table.Column>Loại xe</Table.Column>
                    <Table.Column>Số khoản</Table.Column>
                    <Table.Column>Phải thu</Table.Column>
                    <Table.Column>Đã thu ròng</Table.Column>
                    <Table.Column>Còn lại</Table.Column>
                    <Table.Column>Tỷ lệ thu</Table.Column>
                  </Table.Header>
                  <Table.Body>
                    {stats.data.items.map((row) => (
                      <Table.Row
                        key={`${row.serviceMonth}-${row.feeCode}`}
                        id={`${row.serviceMonth}-${row.feeCode}`}
                      >
                        <Table.Cell>{formatMonth(row.serviceMonth)}</Table.Cell>
                        <Table.Cell>{vehicleFeeCodeLabel[row.feeCode]}</Table.Cell>
                        <Table.Cell>{row.chargeCount}</Table.Cell>
                        <Table.Cell>{formatVnd(row.amountDue)}</Table.Cell>
                        <Table.Cell>{formatVnd(row.netCollected)}</Table.Cell>
                        <Table.Cell>{formatVnd(row.outstanding)}</Table.Cell>
                        <Table.Cell>{formatRate(row.collectionRate)}</Table.Cell>
                      </Table.Row>
                    ))}
                  </Table.Body>
                </Table.Content>
              </Table.ScrollContainer>
            </Table>
          )}
        </>
      ) : null}
    </section>
  )
}

function Kpi({ label, value }: { label: string; value: string }) {
  return (
    <div className="rounded-xl border border-default p-4">
      <p className="text-default-500 text-sm">{label}</p>
      <p className="text-xl font-semibold">{value}</p>
    </div>
  )
}
