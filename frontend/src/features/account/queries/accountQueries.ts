import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import {
  disableStaffAccount,
  issueStaffAccount,
  listAccounts,
  restoreStaffAccount,
  sendReplacementActivationLink,
} from '../api/accounts'
import type { StaffAccountRequest } from '../types'

// Feature-prefixed keys per docs/development/conventions.md.
export const accountKeys = {
  all: ['account'] as const,
  list: (page: number, size: number) => [...accountKeys.all, 'list', page, size] as const,
}

export function useAccountList(page: number, size: number) {
  return useQuery({
    queryKey: accountKeys.list(page, size),
    queryFn: () => listAccounts(page, size),
  })
}

function useInvalidateAccounts() {
  const queryClient = useQueryClient()
  return () => queryClient.invalidateQueries({ queryKey: accountKeys.all })
}

export function useIssueStaffAccount() {
  const invalidate = useInvalidateAccounts()
  return useMutation({
    mutationFn: (body: StaffAccountRequest) => issueStaffAccount(body),
    onSuccess: () => invalidate(),
  })
}

export function useSendReplacementLink() {
  const invalidate = useInvalidateAccounts()
  return useMutation({
    mutationFn: (id: string) => sendReplacementActivationLink(id),
    onSuccess: () => invalidate(),
  })
}

export function useDisableAccount() {
  const invalidate = useInvalidateAccounts()
  return useMutation({
    mutationFn: (input: { id: string; reason: string }) =>
      disableStaffAccount(input.id, input.reason),
    onSuccess: () => invalidate(),
  })
}

export function useRestoreAccount() {
  const invalidate = useInvalidateAccounts()
  return useMutation({
    mutationFn: (input: { id: string; reason: string }) =>
      restoreStaffAccount(input.id, input.reason),
    onSuccess: () => invalidate(),
  })
}
