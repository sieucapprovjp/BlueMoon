import type { VehicleStatus, VehicleType } from './types/vehicle'

export const VEHICLE_TYPE_LABELS: Record<VehicleType, string> = {
  MOTORCYCLE: 'Xe máy',
  CAR: 'Ô tô',
}

export const VEHICLE_TYPE_OPTIONS: { id: VehicleType; label: string }[] = [
  { id: 'MOTORCYCLE', label: VEHICLE_TYPE_LABELS.MOTORCYCLE },
  { id: 'CAR', label: VEHICLE_TYPE_LABELS.CAR },
]

export const VEHICLE_STATUS_LABELS: Record<VehicleStatus, string> = {
  ACTIVE: 'Đang đăng ký',
  ENDED: 'Đã ngừng',
}
