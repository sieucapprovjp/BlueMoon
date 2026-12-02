import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import {
  archivePerson,
  createPerson,
  getPerson,
  listPeople,
  restorePerson,
  updatePerson,
} from '../api/people'
import type { PersonListQuery, PersonRequest } from '../types/person'

// Feature-prefixed keys per docs/development/conventions.md.
export const personKeys = {
  all: ['person'] as const,
  lists: () => [...personKeys.all, 'list'] as const,
  list: (query: PersonListQuery) => [...personKeys.lists(), query] as const,
  detail: (id: string) => [...personKeys.all, 'detail', id] as const,
}

export function usePersonList(query: PersonListQuery) {
  return useQuery({
    queryKey: personKeys.list(query),
    queryFn: () => listPeople(query),
  })
}

export function usePerson(id: string | undefined) {
  return useQuery({
    queryKey: personKeys.detail(id ?? 'missing'),
    queryFn: () => getPerson(id as string),
    enabled: Boolean(id),
  })
}

function useInvalidatePeople() {
  const queryClient = useQueryClient()
  return () => queryClient.invalidateQueries({ queryKey: personKeys.all })
}

export function useCreatePerson() {
  const invalidate = useInvalidatePeople()
  return useMutation({
    mutationFn: (body: PersonRequest) => createPerson(body),
    onSuccess: () => invalidate(),
  })
}

export function useUpdatePerson(id: string) {
  const invalidate = useInvalidatePeople()
  return useMutation({
    mutationFn: (body: PersonRequest) => updatePerson(id, body),
    onSuccess: () => invalidate(),
  })
}

export function useArchivePerson() {
  const invalidate = useInvalidatePeople()
  return useMutation({
    mutationFn: (id: string) => archivePerson(id),
    onSuccess: () => invalidate(),
  })
}

export function useRestorePerson() {
  const invalidate = useInvalidatePeople()
  return useMutation({
    mutationFn: (id: string) => restorePerson(id),
    onSuccess: () => invalidate(),
  })
}
