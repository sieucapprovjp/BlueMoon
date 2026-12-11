import { Chip } from '@heroui/react'
import type { OccupancyStatus } from '../types/apartment'

const LABELS: Record<OccupancyStatus, string> = {
  VACANT: 'Trống',
  OWNER_OCCUPIED: 'Chủ sở hữu đang ở',
  TENANT: 'Cho thuê',
}

export function OccupancyStatusChip({ status }: { status: OccupancyStatus | undefined }) {
  if (!status) return <span className="text-default-500">Chưa có thông tin cư trú</span>
  return (
    <Chip size="sm" variant="soft" color={status === 'VACANT' ? 'default' : 'success'}>
      <Chip.Label>{LABELS[status]}</Chip.Label>
    </Chip>
  )
}
