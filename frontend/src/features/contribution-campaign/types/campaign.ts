export type CampaignStatus = 'DRAFT' | 'ACTIVE' | 'CLOSED' | 'CANCELLED'

export interface ContributionCampaign {
  id: string
  name: string
  description?: string
  startDate: string
  endDate: string
  targetAmount?: number
  suggestedAmount?: number
  status: CampaignStatus
  createdAt: string
  updatedAt: string
}

export interface CampaignListResponse {
  items: ContributionCampaign[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

export interface CampaignListQuery {
  page: number
  size: number
  sort?: string
  q?: string
  status?: CampaignStatus
  dateFrom?: string
  dateTo?: string
}

export interface CampaignRequest {
  name: string
  description?: string
  startDate: string
  endDate: string
  targetAmount?: number
  suggestedAmount?: number
}
