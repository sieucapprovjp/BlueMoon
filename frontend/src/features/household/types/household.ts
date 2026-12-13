// Mirrors the C2 household schemas in contracts/openapi.yaml.
export type HouseholdStatus = 'ACTIVE' | 'CLOSED'
export type HouseholdStatusFilter = HouseholdStatus | 'ALL'

export interface HouseholdHeadSummary {
  termId: string
  personId: string
  fullName: string
  startDate: string
}

export interface HouseholdOccupancySummary {
  occupancyId: string
  apartmentId: string
  apartmentCode: string
  occupancyType: 'OWNER_OCCUPIED' | 'TENANT'
  startDate: string
}

export interface Household {
  id: string
  status: HouseholdStatus
  currentHead?: HouseholdHeadSummary
  currentOccupancy?: HouseholdOccupancySummary
  activeMemberCount: number
  closedAt?: string
  closeReason?: string
  createdAt: string
  updatedAt: string
}

export interface HouseholdMember {
  id: string
  householdId: string
  personId: string
  fullName: string
  nationalId?: string
  isCurrentHead: boolean
  startDate: string
  endDate?: string
  createdAt: string
}

export interface HouseholdDetail extends Household {
  members: HouseholdMember[]
}

export interface HouseholdHeadTerm {
  id: string
  householdId: string
  personId: string
  fullName: string
  startDate: string
  endDate?: string
  createdAt: string
}

// Flat pagination fields, as in the C2 list schemas.
export interface HouseholdListResponse {
  items: Household[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

export interface HouseholdListQuery {
  page: number
  size: number
  sort?: string
  q?: string
  status?: HouseholdStatus
  apartmentId?: string
  headPersonId?: string
  memberPersonId?: string
}

export interface HouseholdCreateRequest {
  headPersonId: string
  startDate: string
  memberPersonIds?: string[]
}

export interface HouseholdMemberAddRequest {
  personId: string
  startDate: string
  endPriorMembership?: boolean
}
