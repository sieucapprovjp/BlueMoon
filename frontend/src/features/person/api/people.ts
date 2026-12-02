import { apiClient } from '@/lib/api/client'
import type { Person, PersonListQuery, PersonListResponse, PersonRequest } from '../types/person'

const BASE_PATH = '/api/v1/people'

function toQueryParams(query: PersonListQuery): Record<string, string | number> {
  const params: Record<string, string | number> = {
    page: query.page,
    size: query.size,
    sort: query.sort ?? 'fullName,asc',
  }

  const q = query.q?.trim()
  if (q) params.q = q
  if (query.nationalId?.trim()) params.nationalId = query.nationalId.trim()
  if (query.email?.trim()) params.email = query.email.trim()
  if (query.phone?.trim()) params.phone = query.phone.trim()
  if (query.status !== undefined) params.status = query.status

  return params
}

// Thin functions over the shared Axios instance. Presentation components call
// these through the feature query hooks, never Axios directly.
export async function listPeople(query: PersonListQuery): Promise<PersonListResponse> {
  const response = await apiClient.get<PersonListResponse>(BASE_PATH, {
    params: toQueryParams(query),
  })
  return response.data
}

export async function getPerson(id: string): Promise<Person> {
  const response = await apiClient.get<Person>(`${BASE_PATH}/${id}`)
  return response.data
}

export async function createPerson(body: PersonRequest): Promise<Person> {
  const response = await apiClient.post<Person>(BASE_PATH, body)
  return response.data
}

export async function updatePerson(id: string, body: PersonRequest): Promise<Person> {
  const response = await apiClient.patch<Person>(`${BASE_PATH}/${id}`, body)
  return response.data
}

export async function archivePerson(id: string): Promise<Person> {
  const response = await apiClient.post<Person>(`${BASE_PATH}/${id}/archive`)
  return response.data
}

export async function restorePerson(id: string): Promise<Person> {
  const response = await apiClient.post<Person>(`${BASE_PATH}/${id}/restore`)
  return response.data
}
