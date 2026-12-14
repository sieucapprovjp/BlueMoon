import { Button, Chip, Modal } from '@heroui/react'
import { formatDate, formatTimestamp } from '@/lib/format/date'
import { KIND_COPY, STATUS_COLORS, STATUS_LABELS } from '../format'
import type { TemporaryRecord, TemporaryRecordKind } from '../types/temporaryRecord'

interface TemporaryRecordDetailDialogProps {
  kind: TemporaryRecordKind
  record: TemporaryRecord
  personName: string
  apartmentCode?: string
}

function Row({ label, value }: { label: string; value: string }) {
  return (
    <div className="grid grid-cols-3 gap-2 py-1.5">
      <dt className="text-default-500 text-sm">{label}</dt>
      <dd className="col-span-2 text-sm break-words">{value}</dd>
    </div>
  )
}

/** The contract has no detail operation; this shows the list item the backend already returned. */
export function TemporaryRecordDetailDialog({
  kind,
  record,
  personName,
  apartmentCode,
}: TemporaryRecordDetailDialogProps) {
  const copy = KIND_COPY[kind]
  const title = `Chi tiết ${copy.noun}`

  return (
    <Modal>
      <Button
        size="sm"
        variant="tertiary"
        aria-label={`Xem chi tiết ${copy.noun} của ${personName}`}
      >
        Chi tiết
      </Button>
      <Modal.Backdrop>
        <Modal.Container>
          <Modal.Dialog aria-label={title}>
            <Modal.CloseTrigger />
            <Modal.Header>
              <Modal.Heading>{title}</Modal.Heading>
            </Modal.Header>
            <Modal.Body>
              <dl className="divide-y divide-default">
                <Row label="Cư dân" value={personName} />
                <Row label="Mã hộ" value={record.householdId} />
                {'apartmentId' in record ? (
                  <Row label="Căn hộ" value={apartmentCode ?? record.apartmentId} />
                ) : null}
                <Row label="Ngày bắt đầu" value={formatDate(record.startDate)} />
                <Row label="Kết thúc dự kiến" value={formatDate(record.expectedEndDate)} />
                {record.actualEndDate ? (
                  <Row label="Kết thúc thực tế" value={formatDate(record.actualEndDate)} />
                ) : null}
                <Row
                  label={copy.placeLabel}
                  value={'destination' in record ? record.destination : record.previousLocation}
                />
                <Row label="Lý do" value={record.reason} />
                <div className="grid grid-cols-3 gap-2 py-1.5">
                  <dt className="text-default-500 text-sm">Trạng thái</dt>
                  <dd className="col-span-2">
                    <Chip size="sm" variant="soft" color={STATUS_COLORS[record.status]}>
                      <Chip.Label>{STATUS_LABELS[record.status]}</Chip.Label>
                    </Chip>
                  </dd>
                </div>
                {record.cancelledAt ? (
                  <Row label="Hủy lúc" value={formatTimestamp(record.cancelledAt)} />
                ) : null}
                <Row label="Tạo lúc" value={formatTimestamp(record.createdAt)} />
                <Row label="Cập nhật lúc" value={formatTimestamp(record.updatedAt)} />
              </dl>
            </Modal.Body>
            <Modal.Footer>
              <Button slot="close" variant="secondary">
                Đóng
              </Button>
            </Modal.Footer>
          </Modal.Dialog>
        </Modal.Container>
      </Modal.Backdrop>
    </Modal>
  )
}
