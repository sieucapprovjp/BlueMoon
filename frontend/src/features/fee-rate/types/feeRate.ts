export type FeeCode = 'SERVICE_FEE' | 'MANAGEMENT_FEE'

export interface FeeRate {
  id: string
  feeCode: FeeCode
  rateVndPerSquareMeter: number
  effectiveFrom: string
  effectiveTo?: string
  createdAt: string
  updatedAt: string
}

/** E1 lists use the flat pagination shape from docs/architecture/api.md. */
export interface FeeRateListResponse {
  items: FeeRate[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

export interface FeeRateListQuery {
  page: number
  size: number
  sort?: string
  feeCode?: FeeCode
  effectiveMonth?: string
}

export interface FeeRateRequest {
  feeCode: FeeCode
  rateVndPerSquareMeter: number
  effectiveFrom: string
  effectiveTo?: string
}

export interface FeeRateCloseRequest {
  effectiveTo: string
}
