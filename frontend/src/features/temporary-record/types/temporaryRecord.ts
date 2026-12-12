// Types mirror the `TemporaryAbsence*` and `TemporaryResidence*` schemas in
// contracts/openapi.yaml. Keep them in sync with the contract, not with backend internals.

import type { PageMetadata } from '@/lib/api/types'

export type TemporaryRecordKind = 'absence' | 'residence'

export type TemporaryRecordStatus = 'REGISTERED' | 'ENDED' | 'CANCELLED'

/** `ALL` is a UI-only value; the API omits `status` to include every status. */
export type TemporaryRecordStatusFilter = TemporaryRecordStatus | 'ALL'

/** Calendar date (`YYYY-MM-DD`, Asia/Ho_Chi_Minh). */
export type IsoDate = string

interface TemporaryRecordBase {
  id: string
  personId: string
  householdId: string
  startDate: IsoDate
  expectedEndDate: IsoDate
  reason: string
  status: TemporaryRecordStatus
  /** Present only for `ENDED` records. */
  actualEndDate?: IsoDate
  /** Present only for `CANCELLED` records. */
  cancelledAt?: string
  createdAt: string
  updatedAt: string
}

export interface TemporaryAbsence extends TemporaryRecordBase {
  destination: string
}

export interface TemporaryResidence extends TemporaryRecordBase {
  apartmentId: string
  previousLocation: string
}

export type TemporaryRecord = TemporaryAbsence | TemporaryResidence

export interface TemporaryAbsenceRequest {
  personId: string
  householdId: string
  startDate: IsoDate
  expectedEndDate: IsoDate
  destination: string
  reason: string
}

export interface TemporaryResidenceRequest {
  personId: string
  householdId: string
  apartmentId: string
  startDate: IsoDate
  expectedEndDate: IsoDate
  previousLocation: string
  reason: string
}

/** Partial update of a registered record; at least one field is required. */
export interface TemporaryRecordUpdateFields {
  startDate?: IsoDate
  expectedEndDate?: IsoDate
  reason?: string
}

export interface TemporaryAbsenceUpdate extends TemporaryRecordUpdateFields {
  destination?: string
}

export interface TemporaryResidenceUpdate extends TemporaryRecordUpdateFields {
  previousLocation?: string
}

export interface TemporaryRecordEndRequest {
  actualEndDate: IsoDate
}

/** The temporary-record list responses use flat pagination metadata (unlike people/apartments). */
export interface TemporaryRecordListResponse<T extends TemporaryRecord> extends PageMetadata {
  items: T[]
}

export interface TemporaryRecordListQuery {
  page: number
  size: number
  sort?: string
  personId?: string
  householdId?: string
  status?: TemporaryRecordStatus
  /** Inclusive lower bound. */
  dateFrom?: IsoDate
  /** Exclusive upper bound. */
  dateTo?: IsoDate
}

export interface KindMap {
  absence: {
    record: TemporaryAbsence
    request: TemporaryAbsenceRequest
    update: TemporaryAbsenceUpdate
  }
  residence: {
    record: TemporaryResidence
    request: TemporaryResidenceRequest
    update: TemporaryResidenceUpdate
  }
}
