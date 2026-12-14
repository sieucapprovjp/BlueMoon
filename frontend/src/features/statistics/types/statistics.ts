import type { CampaignStatus } from '@/features/contribution-campaign/types/campaign'
import type { FeeCode } from '@/features/fee-rate/types/feeRate'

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
