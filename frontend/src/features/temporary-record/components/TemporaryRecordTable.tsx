import { Chip, Table } from '@heroui/react'
import { formatDate } from '@/lib/format/date'
import { KIND_COPY, STATUS_COLORS, STATUS_LABELS } from '../format'
import type { TemporaryRecord, TemporaryRecordKind } from '../types/temporaryRecord'
import { CancelRecordDialog } from './CancelRecordDialog'
import { EditRecordDialog } from './EditRecordDialog'
import { EndRecordDialog } from './EndRecordDialog'
import { TemporaryRecordDetailDialog } from './TemporaryRecordDetailDialog'

interface TemporaryRecordTableProps {
  kind: TemporaryRecordKind
  items: TemporaryRecord[]
  personNames: Record<string, string>
  apartmentCodes: Record<string, string>
}

export function TemporaryRecordTable({
  kind,
  items,
  personNames,
  apartmentCodes,
}: TemporaryRecordTableProps) {
  const copy = KIND_COPY[kind]

  return (
    <Table>
      <Table.ScrollContainer>
        <Table.Content aria-label={`Danh sách ${copy.noun}`}>
          <Table.Header>
            <Table.Column isRowHeader>Cư dân</Table.Column>
            {kind === 'residence' ? <Table.Column>Căn hộ</Table.Column> : null}
            <Table.Column>{copy.placeLabel}</Table.Column>
            <Table.Column>Bắt đầu</Table.Column>
            <Table.Column>Kết thúc dự kiến</Table.Column>
            <Table.Column>Kết thúc thực tế</Table.Column>
            <Table.Column>Trạng thái</Table.Column>
            <Table.Column>Thao tác</Table.Column>
          </Table.Header>
          <Table.Body>
            {items.map((record) => {
              const personName = personNames[record.personId] ?? record.personId
              const apartmentCode =
                'apartmentId' in record
                  ? (apartmentCodes[record.apartmentId] ?? record.apartmentId)
                  : undefined
              return (
                <Table.Row key={record.id} id={record.id}>
                  <Table.Cell>{personName}</Table.Cell>
                  {kind === 'residence' ? <Table.Cell>{apartmentCode}</Table.Cell> : null}
                  <Table.Cell>
                    {'destination' in record ? record.destination : record.previousLocation}
                  </Table.Cell>
                  <Table.Cell>{formatDate(record.startDate)}</Table.Cell>
                  <Table.Cell>{formatDate(record.expectedEndDate)}</Table.Cell>
                  <Table.Cell>{formatDate(record.actualEndDate)}</Table.Cell>
                  <Table.Cell>
                    <Chip size="sm" variant="soft" color={STATUS_COLORS[record.status]}>
                      <Chip.Label>{STATUS_LABELS[record.status]}</Chip.Label>
                    </Chip>
                  </Table.Cell>
                  <Table.Cell>
                    <div className="flex flex-wrap items-center gap-2">
                      <TemporaryRecordDetailDialog
                        kind={kind}
                        record={record}
                        personName={personName}
                        apartmentCode={apartmentCode}
                      />
                      {record.status === 'REGISTERED' ? (
                        <>
                          <EditRecordDialog kind={kind} record={record} personName={personName} />
                          <EndRecordDialog kind={kind} record={record} personName={personName} />
                          <CancelRecordDialog kind={kind} record={record} personName={personName} />
                        </>
                      ) : null}
                    </div>
                  </Table.Cell>
                </Table.Row>
              )
            })}
          </Table.Body>
        </Table.Content>
      </Table.ScrollContainer>
    </Table>
  )
}
