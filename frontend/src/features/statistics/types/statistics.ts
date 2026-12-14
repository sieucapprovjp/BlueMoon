import type { CampaignStatus } from '@/features/contribution-campaign/types/campaign'
import type { FeeCode } from '@/features/fee-rate/types/feeRate'
import type { ParkingFeeCode } from '@/features/parking-fee/types/parkingFee'
import type { UtilityType } from '@/features/utility-charge/types/utilityCharge'

export interface MandatoryFeeStatisticsRow {
  billingMonth: string
  feeCode: FeeCode
  chargeCount: number
  amountDue: number
  netCollected: number
  outstanding: number
  /** netCollected / amountDue to four decimals; null when nothing is due. */
  collectionRate: number | null
}

export interface MandatoryFeeStatisticsTotals {
  amountDue: number
  netCollected: number
  outstanding: number
  collectionRate: number | null
}

export interface MandatoryFeeStatistics {
  items: MandatoryFeeStatisticsRow[]
  totals: MandatoryFeeStatisticsTotals
}

export interface MandatoryFeeStatisticsQuery {
  monthFrom?: string
  monthTo?: string
  feeCode?: FeeCode
}

export interface ContributionStatisticsRow {
  campaignId: string
  campaignName: string
  campaignStatus: CampaignStatus
  targetAmount?: number
  receiptCount: number
  netAmount: number
}

export interface ContributionStatistics {
  items: ContributionStatisticsRow[]
  totalNetAmount: number
  totalReceiptCount: number
}

export interface ContributionStatisticsQuery {
  paidFrom?: string
  paidTo?: string
  campaignId?: string
}

interface FamilyStatisticsRowBase {
  chargeCount: number
  amountDue: number
  netCollected: number
  outstanding: number
  /** netCollected / amountDue to four decimals; null when nothing is due. */
  collectionRate: number | null
}

export interface ParkingFeeStatisticsRow extends FamilyStatisticsRowBase {
  billingMonth: string
  feeCode: ParkingFeeCode
}

export interface UtilityChargeStatisticsRow extends FamilyStatisticsRowBase {
  serviceMonth: string
  utilityType: UtilityType
}

export type FamilyStatisticsTotals = MandatoryFeeStatisticsTotals

export interface ParkingFeeStatistics {
  items: ParkingFeeStatisticsRow[]
  totals: FamilyStatisticsTotals
}

export interface UtilityChargeStatistics {
  items: UtilityChargeStatisticsRow[]
  totals: FamilyStatisticsTotals
}

export interface ParkingFeeStatisticsQuery {
  monthFrom?: string
  monthTo?: string
  feeCode?: ParkingFeeCode
}

export interface UtilityChargeStatisticsQuery {
  monthFrom?: string
  monthTo?: string
  utilityType?: UtilityType
}
