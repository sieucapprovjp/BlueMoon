import type { ParkingFeeCode } from './types/parkingFee'

export const PARKING_FEE_LABELS: Record<ParkingFeeCode, string> = {
  MOTORCYCLE_PARKING: 'Phí gửi xe máy',
  CAR_PARKING: 'Phí gửi ô tô',
}

export const PARKING_FEE_OPTIONS: { id: ParkingFeeCode; label: string }[] = [
  { id: 'MOTORCYCLE_PARKING', label: PARKING_FEE_LABELS.MOTORCYCLE_PARKING },
  { id: 'CAR_PARKING', label: PARKING_FEE_LABELS.CAR_PARKING },
]
