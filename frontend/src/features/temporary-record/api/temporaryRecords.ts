import { apiClient } from '@/lib/api/client'
import type {
  KindMap,
  TemporaryRecordEndRequest,
  TemporaryRecordKind,
  TemporaryRecordListQuery,
  TemporaryRecordListResponse,
} from '../types/temporaryRecord'

const BASE_PATHS: Record<TemporaryRecordKind, string> = {
  absence: '/api/v1/temporary-absences',
  residence: '/api/v1/temporary-residences',
}

function toQueryParams(query: TemporaryRecordListQuery): Record<string, string | number> {
  const params: Record<string, string | number> = {
    page: query.page,
    size: query.size,
    sort: query.sort ?? 'startDate,desc',
  }

  if (query.personId) params.personId = query.personId
  if (query.householdId) params.householdId = query.householdId
  if (query.status) params.status = query.status
  if (query.dateFrom) params.dateFrom = query.dateFrom
  if (query.dateTo) params.dateTo = query.dateTo

  return params
}

// Thin functions over the shared Axios instance. Presentation components call
// these through the feature query hooks, never Axios directly. The contract has
// no detail operation: edits start from the list item, and only REGISTERED records can be edited.
export async function listTemporaryRecords<K extends TemporaryRecordKind>(
  kind: K,
  query: TemporaryRecordListQuery,
): Promise<TemporaryRecordListResponse<KindMap[K]['record']>> {
  const response = await apiClient.get<TemporaryRecordListResponse<KindMap[K]['record']>>(
    BASE_PATHS[kind],
    { params: toQueryParams(query) },
  )
  return response.data
}

export async function registerTemporaryRecord<K extends TemporaryRecordKind>(
  kind: K,
  body: KindMap[K]['request'],
): Promise<KindMap[K]['record']> {
  const response = await apiClient.post<KindMap[K]['record']>(BASE_PATHS[kind], body)
  return response.data
}

export async function updateTemporaryRecord<K extends TemporaryRecordKind>(
  kind: K,
  id: string,
  body: KindMap[K]['update'],
): Promise<KindMap[K]['record']> {
  const response = await apiClient.patch<KindMap[K]['record']>(`${BASE_PATHS[kind]}/${id}`, body)
  return response.data
}

export async function endTemporaryRecord<K extends TemporaryRecordKind>(
  kind: K,
  id: string,
  body: TemporaryRecordEndRequest,
): Promise<KindMap[K]['record']> {
  const response = await apiClient.post<KindMap[K]['record']>(`${BASE_PATHS[kind]}/${id}/end`, body)
  return response.data
}

export async function cancelTemporaryRecord<K extends TemporaryRecordKind>(
  kind: K,
  id: string,
): Promise<KindMap[K]['record']> {
  const response = await apiClient.post<KindMap[K]['record']>(`${BASE_PATHS[kind]}/${id}/cancel`)
  return response.data
}
