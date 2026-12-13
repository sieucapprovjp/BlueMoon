import { apiClient } from '@/lib/api/client'
import type {
  Household,
  HouseholdCreateRequest,
  HouseholdDetail,
  HouseholdHeadTerm,
  HouseholdListQuery,
  HouseholdListResponse,
  HouseholdMember,
  HouseholdMemberAddRequest,
} from '../types/household'

const BASE = '/api/v1/households'

export async function listHouseholds(query: HouseholdListQuery): Promise<HouseholdListResponse> {
  const { data } = await apiClient.get<HouseholdListResponse>(BASE, { params: query })
  return data
}

export async function getHousehold(id: string): Promise<HouseholdDetail> {
  const { data } = await apiClient.get<HouseholdDetail>(`${BASE}/${id}`)
  return data
}

export async function createHousehold(body: HouseholdCreateRequest): Promise<HouseholdDetail> {
  const { data } = await apiClient.post<HouseholdDetail>(BASE, body)
  return data
}

export async function addHouseholdMember(
  id: string,
  body: HouseholdMemberAddRequest,
): Promise<HouseholdMember> {
  const { data } = await apiClient.post<HouseholdMember>(`${BASE}/${id}/members`, body)
  return data
}

export async function endHouseholdMember(
  id: string,
  memberId: string,
  endDate: string,
): Promise<HouseholdMember> {
  const { data } = await apiClient.post<HouseholdMember>(`${BASE}/${id}/members/${memberId}/end`, {
    endDate,
  })
  return data
}

export async function listHouseholdHeadHistory(id: string): Promise<HouseholdHeadTerm[]> {
  const { data } = await apiClient.get<HouseholdHeadTerm[]>(`${BASE}/${id}/head-history`)
  return data
}

export async function transferHouseholdHead(
  id: string,
  newHeadPersonId: string,
  effectiveDate: string,
): Promise<HouseholdHeadTerm> {
  const { data } = await apiClient.post<HouseholdHeadTerm>(`${BASE}/${id}/head/transfer`, {
    newHeadPersonId,
    effectiveDate,
  })
  return data
}

export async function closeHousehold(id: string, closeReason: string): Promise<HouseholdDetail> {
  const { data } = await apiClient.post<HouseholdDetail>(`${BASE}/${id}/close`, { closeReason })
  return data
}

export type { Household }
