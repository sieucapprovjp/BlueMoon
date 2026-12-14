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
import { FEE_CODE_LABELS, FEE_CODE_OPTIONS } from '@/features/fee-rate/format'
import type { FeeCode } from '@/features/fee-rate/types/feeRate'
import { isFirstOfMonth } from '@/features/fee-rate/validation'
import { toApiError } from '@/lib/api/errors'
import { formatVnd } from '@/lib/format/currency'
import { formatMonth } from '@/lib/format/date'
import { formatRate } from '@/lib/format/number'
import { ErrorBanner, LoadingRows } from '@/components/ui/QueryState'
import { barWidth } from '../format'
import { useMandatoryFeeStatistics } from '../queries/statisticsQueries'
import type { MandatoryFeeStatisticsQuery } from '../types/statistics'

interface Filters {
  monthFrom: string
  monthTo: string
  feeCode: '' | FeeCode
}

const ALL = 'ALL'

function validate(filters: Filters): { monthFrom?: string; monthTo?: string } {
  const errors: { monthFrom?: string; monthTo?: string } = {}
  if (filters.monthFrom && !isFirstOfMonth(filters.monthFrom)) {
    errors.monthFrom = 'Chọn ngày đầu tiên của tháng.'
  }
  if (filters.monthTo && !isFirstOfMonth(filters.monthTo)) {
    errors.monthTo = 'Chọn ngày đầu tiên của tháng.'
  } else if (filters.monthFrom && filters.monthTo && filters.monthFrom > filters.monthTo) {
    errors.monthTo = 'Tháng kết thúc phải sau hoặc bằng tháng bắt đầu.'
  }
  return errors
}

function toQuery(filters: Filters): MandatoryFeeStatisticsQuery {
  return {
    ...(filters.monthFrom ? { monthFrom: filters.monthFrom } : {}),
    ...(filters.monthTo ? { monthTo: filters.monthTo } : {}),
    ...(filters.feeCode ? { feeCode: filters.feeCode } : {}),
  }
}

export function MandatoryFeeStatisticsPanel({
  initial,
}: {
  initial: { monthFrom: string; monthTo: string }
}) {
  const [draft, setDraft] = useState<Filters>({ ...initial, feeCode: '' })
  const [applied, setApplied] = useState<Filters>({ ...initial, feeCode: '' })
  const stats = useMandatoryFeeStatistics(toQuery(applied))
  const errors = validate(draft)

  return (
    <section className="flex flex-col gap-4" aria-label="Thống kê phí bắt buộc">
      <h2 className="text-xl font-semibold">Thu phí bắt buộc theo tháng</h2>

      <Form
        className="flex flex-col gap-4 rounded-xl border border-default p-4"
        onSubmit={(event) => {
          event.preventDefault()
          if (Object.keys(errors).length === 0) setApplied(draft)
        }}
      >
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
          <TextField
            value={draft.monthFrom}
            onChange={(monthFrom) => setDraft({ ...draft, monthFrom })}
            type="date"
            isInvalid={Boolean(errors.monthFrom)}
          >
            <Label>Từ tháng</Label>
            <Input />
            <FieldError>{errors.monthFrom}</FieldError>
          </TextField>
          <TextField
            value={draft.monthTo}
            onChange={(monthTo) => setDraft({ ...draft, monthTo })}
            type="date"
            isInvalid={Boolean(errors.monthTo)}
          >
            <Label>Đến tháng</Label>
            <Input />
            <FieldError>{errors.monthTo}</FieldError>
          </TextField>
          <Select
            selectedKey={draft.feeCode || ALL}
            onSelectionChange={(key) =>
              setDraft({ ...draft, feeCode: key === ALL ? '' : (String(key) as FeeCode) })
            }
          >
            <Label>Loại phí</Label>
            <Select.Trigger>
              <Select.Value />
              <Select.Indicator />
            </Select.Trigger>
            <Select.Popover>
              <ListBox>
                <ListBox.Item id={ALL} textValue="Tất cả loại phí">
                  Tất cả loại phí
                </ListBox.Item>
                {FEE_CODE_OPTIONS.map((option) => (
                  <ListBox.Item key={option.id} id={option.id} textValue={option.label}>
                    {option.label}
                  </ListBox.Item>
                ))}
              </ListBox>
            </Select.Popover>
          </Select>
        </div>
        <div>
          <Button type="submit" variant="primary" size="sm">
            Xem thống kê
          </Button>
        </div>
      </Form>

      {stats.isPending ? <LoadingRows label="Đang tải thống kê phí" /> : null}
      {stats.error ? (
        <ErrorBanner
          title="Không tải được thống kê phí"
          error={toApiError(stats.error)}
          onRetry={() => void stats.refetch()}
        />
      ) : null}

      {stats.data ? (
        <>
          <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
            <Kpi label="Phải thu" value={formatVnd(stats.data.totals.amountDue)} />
            <Kpi label="Đã thu (ròng)" value={formatVnd(stats.data.totals.netCollected)} />
            <Kpi label="Còn phải thu" value={formatVnd(stats.data.totals.outstanding)} />
            <Kpi label="Tỷ lệ thu" value={formatRate(stats.data.totals.collectionRate)} />
          </div>

          {stats.data.items.length === 0 ? (
            <p className="text-default-500">Không có kỳ thu nào trong khoảng đã chọn.</p>
          ) : (
            <Table>
              <Table.ScrollContainer>
                <Table.Content aria-label="Thu phí theo tháng và loại phí">
                  <Table.Header>
                    <Table.Column isRowHeader>Tháng</Table.Column>
                    <Table.Column>Loại phí</Table.Column>
                    <Table.Column>Số khoản</Table.Column>
                    <Table.Column>Phải thu</Table.Column>
                    <Table.Column>Đã thu</Table.Column>
                    <Table.Column>Còn lại</Table.Column>
                    <Table.Column>Tỷ lệ thu</Table.Column>
                  </Table.Header>
                  <Table.Body>
                    {stats.data.items.map((row) => (
                      <Table.Row
                        key={`${row.billingMonth}-${row.feeCode}`}
                        id={`${row.billingMonth}-${row.feeCode}`}
                      >
                        <Table.Cell>{formatMonth(row.billingMonth)}</Table.Cell>
                        <Table.Cell>{FEE_CODE_LABELS[row.feeCode]}</Table.Cell>
                        <Table.Cell>{row.chargeCount}</Table.Cell>
                        <Table.Cell>{formatVnd(row.amountDue)}</Table.Cell>
                        <Table.Cell>{formatVnd(row.netCollected)}</Table.Cell>
                        <Table.Cell>{formatVnd(row.outstanding)}</Table.Cell>
                        <Table.Cell>
                          <div className="flex min-w-32 items-center gap-2">
                            <div
                              className="bg-default-200 h-2 flex-1 rounded-full"
                              role="img"
                              aria-label={`Tỷ lệ thu ${formatRate(row.collectionRate)}`}
                            >
                              <div
                                className="h-2 rounded-full bg-success"
                                style={{ width: `${barWidth(row.collectionRate)}%` }}
                              />
                            </div>
                            <span className="text-sm">{formatRate(row.collectionRate)}</span>
                          </div>
                        </Table.Cell>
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
