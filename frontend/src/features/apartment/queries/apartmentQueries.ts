import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import {
  createApartment,
  getApartment,
  listApartments,
  restoreApartment,
  retireApartment,
  updateApartment,
  listOwnershipHistory,
  assignInitialOwner,
  transferOwner,
  startOccupancy,
  endOccupancy,
} from '../api/apartments'
import type {
  ApartmentListQuery,
  ApartmentRequest,
  InitialOwnerRequest,
  OwnerTransferRequest,
  OccupancyRequest,
} from '../types/apartment'

// Feature-prefixed keys per docs/development/conventions.md.
export const apartmentKeys = {
  all: ['apartment'] as const,
  lists: () => [...apartmentKeys.all, 'list'] as const,
  list: (query: ApartmentListQuery) => [...apartmentKeys.lists(), query] as const,
  detail: (id: string) => [...apartmentKeys.all, 'detail', id] as const,
  ownershipHistory: (id: string) => [...apartmentKeys.all, 'ownership-history', id] as const,
}

export function useApartmentList(query: ApartmentListQuery) {
  return useQuery({
    queryKey: apartmentKeys.list(query),
    queryFn: () => listApartments(query),
  })
}

export function useApartment(id: string | undefined) {
  return useQuery({
    queryKey: apartmentKeys.detail(id ?? 'missing'),
    queryFn: () => getApartment(id as string),
    enabled: Boolean(id),
  })
}

function useInvalidateApartments() {
  const queryClient = useQueryClient()
  return () => queryClient.invalidateQueries({ queryKey: apartmentKeys.all })
}

export function useCreateApartment() {
  const invalidate = useInvalidateApartments()
  return useMutation({
    mutationFn: (body: ApartmentRequest) => createApartment(body),
    onSuccess: () => invalidate(),
  })
}

export function useUpdateApartment(id: string) {
  const invalidate = useInvalidateApartments()
  return useMutation({
    mutationFn: (body: ApartmentRequest) => updateApartment(id, body),
    onSuccess: () => invalidate(),
  })
}

export function useRetireApartment() {
  const invalidate = useInvalidateApartments()
  return useMutation({
    mutationFn: (id: string) => retireApartment(id),
    onSuccess: () => invalidate(),
  })
}

export function useRestoreApartment() {
  const invalidate = useInvalidateApartments()
  return useMutation({
    mutationFn: (id: string) => restoreApartment(id),
    onSuccess: () => invalidate(),
  })
}

export function useOwnershipHistory(id: string | undefined) {
  return useQuery({
    queryKey: apartmentKeys.ownershipHistory(id ?? 'missing'),
    queryFn: () => listOwnershipHistory(id as string),
    enabled: Boolean(id),
  })
}

export function useTransferOwner(id: string) {
  const invalidate = useInvalidateApartments()
  return useMutation({
    mutationFn: (body: OwnerTransferRequest) => transferOwner(id, body),
    onSuccess: () => invalidate(),
  })
}

export function useAssignInitialOwner(id: string) {
  const invalidate = useInvalidateApartments()
  return useMutation({
    mutationFn: (body: InitialOwnerRequest) => assignInitialOwner(id, body),
    onSuccess: () => invalidate(),
  })
}

export function useStartOccupancy(id: string) {
  const invalidate = useInvalidateApartments()
  return useMutation({
    mutationFn: (body: OccupancyRequest) => startOccupancy(id, body),
    onSuccess: () => invalidate(),
  })
}

export function useEndOccupancy(id: string) {
  const invalidate = useInvalidateApartments()
  return useMutation({
    mutationFn: ({ occupancyId, endDate }: { occupancyId: string; endDate: string }) =>
      endOccupancy(id, occupancyId, endDate),
    onSuccess: () => invalidate(),
  })
}
