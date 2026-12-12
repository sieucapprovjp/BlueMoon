import { useMutation, useQueries, useQuery, useQueryClient } from '@tanstack/react-query'
import { getApartment } from '@/features/apartment/api/apartments'
import { apartmentKeys } from '@/features/apartment/queries/apartmentQueries'
import { getPerson } from '@/features/person/api/people'
import { personKeys } from '@/features/person/queries/personQueries'
import {
  cancelTemporaryRecord,
  endTemporaryRecord,
  listTemporaryRecords,
  registerTemporaryRecord,
  updateTemporaryRecord,
} from '../api/temporaryRecords'
import type {
  KindMap,
  TemporaryRecordEndRequest,
  TemporaryRecordKind,
  TemporaryRecordListQuery,
} from '../types/temporaryRecord'

// Feature-prefixed keys per docs/development/conventions.md.
export const temporaryRecordKeys = {
  all: ['temporary-record'] as const,
  kind: (kind: TemporaryRecordKind) => [...temporaryRecordKeys.all, kind] as const,
  list: (kind: TemporaryRecordKind, query: TemporaryRecordListQuery) =>
    [...temporaryRecordKeys.kind(kind), 'list', query] as const,
}

export function useTemporaryRecordList<K extends TemporaryRecordKind>(
  kind: K,
  query: TemporaryRecordListQuery,
) {
  return useQuery({
    queryKey: temporaryRecordKeys.list(kind, query),
    queryFn: () => listTemporaryRecords(kind, query),
  })
}

function useInvalidateKind(kind: TemporaryRecordKind) {
  const queryClient = useQueryClient()
  return () => queryClient.invalidateQueries({ queryKey: temporaryRecordKeys.kind(kind) })
}

export function useRegisterTemporaryRecord<K extends TemporaryRecordKind>(kind: K) {
  const invalidate = useInvalidateKind(kind)
  return useMutation({
    mutationFn: (body: KindMap[K]['request']) => registerTemporaryRecord(kind, body),
    onSuccess: () => invalidate(),
  })
}

export function useUpdateTemporaryRecord<K extends TemporaryRecordKind>(kind: K) {
  const invalidate = useInvalidateKind(kind)
  return useMutation({
    mutationFn: (variables: { id: string; body: KindMap[K]['update'] }) =>
      updateTemporaryRecord(kind, variables.id, variables.body),
    onSuccess: () => invalidate(),
  })
}

export function useEndTemporaryRecord(kind: TemporaryRecordKind) {
  const invalidate = useInvalidateKind(kind)
  return useMutation({
    mutationFn: (variables: { id: string; body: TemporaryRecordEndRequest }) =>
      endTemporaryRecord(kind, variables.id, variables.body),
    onSuccess: () => invalidate(),
  })
}

export function useCancelTemporaryRecord(kind: TemporaryRecordKind) {
  const invalidate = useInvalidateKind(kind)
  return useMutation({
    mutationFn: (id: string) => cancelTemporaryRecord(kind, id),
    onSuccess: () => invalidate(),
  })
}

// Readable labels for the ids on a page of records. The people and apartment
// modules remain the source of truth; an id that cannot be resolved falls back
// to the raw value in the UI rather than blocking the list.
export function usePersonNames(ids: string[]): Record<string, string> {
  const unique = [...new Set(ids)]
  const results = useQueries({
    queries: unique.map((id) => ({
      queryKey: personKeys.detail(id),
      queryFn: () => getPerson(id),
      staleTime: 60_000,
    })),
  })
  const names: Record<string, string> = {}
  unique.forEach((id, index) => {
    const data = results[index]?.data
    if (data) names[id] = data.fullName
  })
  return names
}

export function useApartmentCodes(ids: string[]): Record<string, string> {
  const unique = [...new Set(ids)]
  const results = useQueries({
    queries: unique.map((id) => ({
      queryKey: apartmentKeys.detail(id),
      queryFn: () => getApartment(id),
      staleTime: 60_000,
    })),
  })
  const codes: Record<string, string> = {}
  unique.forEach((id, index) => {
    const data = results[index]?.data
    if (data) codes[id] = data.code
  })
  return codes
}
