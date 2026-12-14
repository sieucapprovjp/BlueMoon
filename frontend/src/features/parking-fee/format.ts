import type { ParkingFeeCode, ParkingWarningCode } from './types/parkingFee'

export const PARKING_FEE_LABELS: Record<ParkingFeeCode, string> = {
  MOTORCYCLE_PARKING: 'Phí gửi xe máy',
  CAR_PARKING: 'Phí gửi ô tô',
}

export const PARKING_FEE_OPTIONS: { id: ParkingFeeCode; label: string }[] = [
  { id: 'MOTORCYCLE_PARKING', label: PARKING_FEE_LABELS.MOTORCYCLE_PARKING },
  { id: 'CAR_PARKING', label: PARKING_FEE_LABELS.CAR_PARKING },
]

export const PARKING_WARNING_LABELS: Record<ParkingWarningCode, string> = {
  APARTMENT_WITHOUT_OWNER: 'Căn hộ chưa có chủ sở hữu vào ngày đầu tháng',
  HOUSEHOLD_WITHOUT_OCCUPANCY: 'Hộ không cư trú căn hộ nào vào ngày đầu tháng',
}
