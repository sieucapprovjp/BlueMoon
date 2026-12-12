import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import {
  addHouseholdMember,
  closeHousehold,
  createHousehold,
  endHouseholdMember,
  getHousehold,
  listHouseholdHeadHistory,
  listHouseholds,
  transferHouseholdHead,
} from '../api/households'
import type {
  HouseholdCreateRequest,
  HouseholdListQuery,
  HouseholdMemberAddRequest,
} from '../types/household'

// Feature-prefixed keys per docs/development/conventions.md.
export const householdKeys = {
  all: ['household'] as const,
  list: (query: HouseholdListQuery) => [...householdKeys.all, 'list', query] as const,
  detail: (id: string) => [...householdKeys.all, 'detail', id] as const,
  heads: (id: string) => [...householdKeys.all, 'heads', id] as const,
}

export function useHouseholdList(query: HouseholdListQuery) {
  return useQuery({ queryKey: householdKeys.list(query), queryFn: () => listHouseholds(query) })
}

export function useHousehold(id: string | undefined) {
  return useQuery({
    queryKey: householdKeys.detail(id ?? ''),
    queryFn: () => getHousehold(id!),
    enabled: Boolean(id),
  })
}

export function useHouseholdHeadHistory(id: string) {
  return useQuery({
    queryKey: householdKeys.heads(id),
    queryFn: () => listHouseholdHeadHistory(id),
  })
}

function useInvalidateHouseholds() {
  const queryClient = useQueryClient()
  return () => queryClient.invalidateQueries({ queryKey: householdKeys.all })
}

export function useCreateHousehold() {
  const invalidate = useInvalidateHouseholds()
  return useMutation({
    mutationFn: (body: HouseholdCreateRequest) => createHousehold(body),
    onSuccess: () => invalidate(),
  })
}

export function useAddHouseholdMember(id: string) {
  const invalidate = useInvalidateHouseholds()
  return useMutation({
    mutationFn: (body: HouseholdMemberAddRequest) => addHouseholdMember(id, body),
    onSuccess: () => invalidate(),
  })
}

export function useEndHouseholdMember(id: string) {
  const invalidate = useInvalidateHouseholds()
  return useMutation({
    mutationFn: (input: { memberId: string; endDate: string }) =>
      endHouseholdMember(id, input.memberId, input.endDate),
    onSuccess: () => invalidate(),
  })
}

export function useTransferHouseholdHead(id: string) {
  const invalidate = useInvalidateHouseholds()
  return useMutation({
    mutationFn: (input: { newHeadPersonId: string; effectiveDate: string }) =>
      transferHouseholdHead(id, input.newHeadPersonId, input.effectiveDate),
    onSuccess: () => invalidate(),
  })
}

export function useCloseHousehold(id: string) {
  const invalidate = useInvalidateHouseholds()
  return useMutation({
    mutationFn: (closeReason: string) => closeHousehold(id, closeReason),
    onSuccess: () => invalidate(),
  })
}
