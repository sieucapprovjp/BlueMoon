export type VehicleFeeCode = 'MOTORCYCLE_PARKING' | 'CAR_PARKING'
export type UtilityType = 'ELECTRICITY' | 'WATER' | 'INTERNET'
export const VEHICLE_FEE_CODES: VehicleFeeCode[] = ['MOTORCYCLE_PARKING', 'CAR_PARKING']
export const vehicleFeeCodeLabel: Record<VehicleFeeCode, string> = {
  MOTORCYCLE_PARKING: 'Phí gửi xe máy',
  CAR_PARKING: 'Phí gửi ô tô',
}

export interface CollectionStatisticsTotals {
  amountDue: number
  netCollected: number
  outstanding: number
  collectionRate: number | null
}

export interface ParkingFeeStatisticsRow {
  serviceMonth: string
  feeCode: VehicleFeeCode
  chargeCount: number
  amountDue: number
  netCollected: number
  outstanding: number
  collectionRate: number | null
}

export interface ParkingFeeStatistics {
  items: ParkingFeeStatisticsRow[]
  totals: CollectionStatisticsTotals
}

export interface UtilityChargeStatisticsRow {
  serviceMonth: string
  utilityType: UtilityType
  chargeCount: number
  amountDue: number
  netCollected: number
  outstanding: number
  collectionRate: number | null
}

export interface UtilityChargeStatistics {
  items: UtilityChargeStatisticsRow[]
  totals: CollectionStatisticsTotals
}

export interface CollectionStatisticsQuery {
  monthFrom?: string
  monthTo?: string
}

export interface ParkingFeeStatisticsQuery extends CollectionStatisticsQuery {
  feeCode?: VehicleFeeCode
}

export interface UtilityChargeStatisticsQuery extends CollectionStatisticsQuery {
  utilityType?: UtilityType
}
