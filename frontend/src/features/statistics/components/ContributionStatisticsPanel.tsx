import { Button, Chip, FieldError, Form, Input, Label, Table, TextField } from '@heroui/react'
import { useState } from 'react'
import { STATUS_COLORS, STATUS_LABELS } from '@/features/contribution-campaign/format'
import { toApiError } from '@/lib/api/errors'
import { formatVnd } from '@/lib/format/currency'
import { formatRate } from '@/lib/format/number'
import { ErrorBanner, LoadingRows } from '@/components/ui/QueryState'
import { barWidth } from '../format'
import { useContributionStatistics } from '../queries/statisticsQueries'
import type { ContributionStatisticsQuery } from '../types/statistics'

interface Filters {
  paidFrom: string
  paidTo: string
}

function toQuery(filters: Filters): ContributionStatisticsQuery {
  return {
    ...(filters.paidFrom ? { paidFrom: filters.paidFrom } : {}),
    ...(filters.paidTo ? { paidTo: filters.paidTo } : {}),
  }
}

export function ContributionStatisticsPanel() {
  const [draft, setDraft] = useState<Filters>({ paidFrom: '', paidTo: '' })
  const [applied, setApplied] = useState<Filters>({ paidFrom: '', paidTo: '' })
  const stats = useContributionStatistics(toQuery(applied))
  const rangeError =
    draft.paidFrom && draft.paidTo && draft.paidFrom > draft.paidTo
      ? 'Ngày kết thúc phải sau hoặc bằng ngày bắt đầu.'
      : undefined

  return (
    <section className="flex flex-col gap-4" aria-label="Thống kê đóng góp">
      <h2 className="text-xl font-semibold">Đóng góp tự nguyện theo đợt</h2>

      <Form
        className="flex flex-col gap-4 rounded-xl border border-default p-4"
        onSubmit={(event) => {
          event.preventDefault()
          if (!rangeError) setApplied(draft)
        }}
      >
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
          <TextField
            value={draft.paidFrom}
            onChange={(paidFrom) => setDraft({ ...draft, paidFrom })}
            type="date"
          >
            <Label>Nộp từ ngày</Label>
            <Input />
          </TextField>
          <TextField
            value={draft.paidTo}
            onChange={(paidTo) => setDraft({ ...draft, paidTo })}
            type="date"
            isInvalid={Boolean(rangeError)}
          >
            <Label>Nộp đến ngày</Label>
            <Input />
            <FieldError>{rangeError}</FieldError>
          </TextField>
        </div>
        <div>
          <Button type="submit" variant="primary" size="sm">
            Xem thống kê
          </Button>
        </div>
      </Form>

      {stats.isPending ? <LoadingRows label="Đang tải thống kê đóng góp" /> : null}
      {stats.error ? (
        <ErrorBanner
          title="Không tải được thống kê đóng góp"
          error={toApiError(stats.error)}
          onRetry={() => void stats.refetch()}
        />
      ) : null}

      {stats.data ? (
        <>
          <div className="grid gap-3 sm:grid-cols-2">
            <div className="rounded-xl border border-default p-4">
              <p className="text-default-500 text-sm">Tổng đóng góp ròng</p>
              <p className="text-xl font-semibold">{formatVnd(stats.data.totalNetAmount)}</p>
            </div>
            <div className="rounded-xl border border-default p-4">
              <p className="text-default-500 text-sm">Số phiếu hiệu lực</p>
              <p className="text-xl font-semibold">{stats.data.totalReceiptCount}</p>
            </div>
          </div>

          {stats.data.items.length === 0 ? (
            <p className="text-default-500">Chưa có đợt ủng hộ nào để thống kê.</p>
          ) : (
            <Table>
              <Table.ScrollContainer>
                <Table.Content aria-label="Đóng góp theo đợt ủng hộ">
                  <Table.Header>
                    <Table.Column isRowHeader>Đợt ủng hộ</Table.Column>
                    <Table.Column>Trạng thái</Table.Column>
                    <Table.Column>Số phiếu</Table.Column>
                    <Table.Column>Đã nhận (ròng)</Table.Column>
                    <Table.Column>Mục tiêu</Table.Column>
                    <Table.Column>Đạt mục tiêu</Table.Column>
                  </Table.Header>
                  <Table.Body>
                    {stats.data.items.map((row) => {
                      const progress =
                        row.targetAmount !== undefined ? row.netAmount / row.targetAmount : null
                      return (
                        <Table.Row key={row.campaignId} id={row.campaignId}>
                          <Table.Cell>{row.campaignName}</Table.Cell>
                          <Table.Cell>
                            <Chip
                              size="sm"
                              variant="soft"
                              color={STATUS_COLORS[row.campaignStatus]}
                            >
                              <Chip.Label>{STATUS_LABELS[row.campaignStatus]}</Chip.Label>
                            </Chip>
                          </Table.Cell>
                          <Table.Cell>{row.receiptCount}</Table.Cell>
                          <Table.Cell>{formatVnd(row.netAmount)}</Table.Cell>
                          <Table.Cell>
                            {row.targetAmount !== undefined ? formatVnd(row.targetAmount) : '—'}
                          </Table.Cell>
                          <Table.Cell>
                            {progress === null ? (
                              '—'
                            ) : (
                              <div className="flex min-w-32 items-center gap-2">
                                <div
                                  className="bg-default-200 h-2 flex-1 rounded-full"
                                  role="img"
                                  aria-label={`Đạt ${formatRate(progress)} mục tiêu`}
                                >
                                  <div
                                    className="bg-primary h-2 rounded-full"
                                    style={{ width: `${barWidth(progress)}%` }}
                                  />
                                </div>
                                <span className="text-sm">{formatRate(progress)}</span>
                              </div>
                            )}
                          </Table.Cell>
                        </Table.Row>
                      )
                    })}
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
