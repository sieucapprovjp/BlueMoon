import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import {
  deregisterVehicle,
  getVehicle,
  listVehicles,
  registerVehicle,
  updateVehicle,
} from '../api/vehicles'
import type {
  VehicleDeregisterRequest,
  VehicleListQuery,
  VehicleRegisterRequest,
  VehicleUpdateRequest,
} from '../types/vehicle'

export const vehicleKeys = {
  all: ['vehicle'] as const,
  lists: () => [...vehicleKeys.all, 'list'] as const,
  list: (query: VehicleListQuery) => [...vehicleKeys.lists(), query] as const,
  detail: (id: string) => [...vehicleKeys.all, 'detail', id] as const,
}

export function useVehicleList(query: VehicleListQuery) {
  return useQuery({ queryKey: vehicleKeys.list(query), queryFn: () => listVehicles(query) })
}

export function useVehicle(id: string | undefined) {
  return useQuery({
    queryKey: vehicleKeys.detail(id ?? ''),
    queryFn: () => getVehicle(id ?? ''),
    enabled: Boolean(id),
  })
}

export function useRegisterVehicle() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (body: VehicleRegisterRequest) => registerVehicle(body),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: vehicleKeys.all }),
  })
}

export function useUpdateVehicle(id: string) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (body: VehicleUpdateRequest) => updateVehicle(id, body),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: vehicleKeys.all }),
  })
}

export function useDeregisterVehicle(id: string) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (body: VehicleDeregisterRequest) => deregisterVehicle(id, body),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: vehicleKeys.all }),
  })
}
