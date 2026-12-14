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
import type { UseQueryResult } from '@tanstack/react-query'
import { isFirstOfMonth } from '@/features/fee-rate/validation'
import { ErrorBanner, LoadingRows } from '@/components/ui/QueryState'
import { toApiError } from '@/lib/api/errors'
import { formatVnd } from '@/lib/format/currency'
import { formatMonth } from '@/lib/format/date'
import { formatRate } from '@/lib/format/number'
import { barWidth, validateMonthRange } from '../format'
import type { FamilyStatisticsTotals } from '../types/statistics'

interface Row {
  chargeCount: number
  amountDue: number
  netCollected: number
  outstanding: number
  collectionRate: number | null
}

interface Filters {
  monthFrom: string
  monthTo: string
  code: string
}

interface FamilyStatisticsPanelProps<R extends Row> {
  title: string
  ariaLabel: string
  tableLabel: string
  codeLabel: string
  allCodesLabel: string
  codeOptions: { id: string; label: string }[]
  codeLabels: Record<string, string>
  initial: { monthFrom: string; monthTo: string }
  loadingLabel: string
  errorTitle: string
  emptyText: string
  rowKey: (row: R) => string
  rowMonth: (row: R) => string
  rowCode: (row: R) => string
  /** Runs the family's query; `code` is empty when no code filter applies. */
  useStatistics: (query: {
    monthFrom?: string
    monthTo?: string
    code?: string
  }) => UseQueryResult<{ items: R[]; totals: FamilyStatisticsTotals }>
}

const ALL = 'ALL'

export function FamilyStatisticsPanel<R extends Row>({
  title,
  ariaLabel,
  tableLabel,
  codeLabel,
  allCodesLabel,
  codeOptions,
  codeLabels,
  initial,
  loadingLabel,
  errorTitle,
  emptyText,
  rowKey,
  rowMonth,
  rowCode,
  useStatistics,
}: FamilyStatisticsPanelProps<R>) {
  const [draft, setDraft] = useState<Filters>({ ...initial, code: '' })
  const [applied, setApplied] = useState<Filters>({ ...initial, code: '' })
  const stats = useStatistics({
    ...(applied.monthFrom ? { monthFrom: applied.monthFrom } : {}),
    ...(applied.monthTo ? { monthTo: applied.monthTo } : {}),
    ...(applied.code ? { code: applied.code } : {}),
  })
  const errors = validateMonthRange(draft, isFirstOfMonth)

  return (
    <section className="flex flex-col gap-4" aria-label={ariaLabel}>
      <h2 className="text-xl font-semibold">{title}</h2>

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
            selectedKey={draft.code || ALL}
            onSelectionChange={(key) =>
              setDraft({ ...draft, code: key === ALL ? '' : String(key) })
            }
          >
            <Label>{codeLabel}</Label>
            <Select.Trigger>
              <Select.Value />
              <Select.Indicator />
            </Select.Trigger>
            <Select.Popover>
              <ListBox>
                <ListBox.Item id={ALL} textValue={allCodesLabel}>
                  {allCodesLabel}
                </ListBox.Item>
                {codeOptions.map((option) => (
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

      {stats.isPending ? <LoadingRows label={loadingLabel} /> : null}
      {stats.error ? (
        <ErrorBanner
          title={errorTitle}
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
            <p className="text-default-500">{emptyText}</p>
          ) : (
            <Table>
              <Table.ScrollContainer>
                <Table.Content aria-label={tableLabel}>
                  <Table.Header>
                    <Table.Column isRowHeader>Tháng</Table.Column>
                    <Table.Column>{codeLabel}</Table.Column>
                    <Table.Column>Số khoản</Table.Column>
                    <Table.Column>Phải thu</Table.Column>
                    <Table.Column>Đã thu</Table.Column>
                    <Table.Column>Còn lại</Table.Column>
                    <Table.Column>Tỷ lệ thu</Table.Column>
                  </Table.Header>
                  <Table.Body>
                    {stats.data.items.map((row) => (
                      <Table.Row key={rowKey(row)} id={rowKey(row)}>
                        <Table.Cell>{formatMonth(rowMonth(row))}</Table.Cell>
                        <Table.Cell>{codeLabels[rowCode(row)] ?? rowCode(row)}</Table.Cell>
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
