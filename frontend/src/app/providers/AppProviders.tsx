import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { Toast } from '@heroui/react'
import type { PropsWithChildren } from 'react'
import { AuthProvider } from '@/features/auth/AuthProvider'
import { installAuthInterceptors } from '@/features/auth/session'
import { apiClient } from '@/lib/api/client'

// Attach bearer tokens and single-flight refresh to every API call (A6).
installAuthInterceptors(apiClient)

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      // Reasonable defaults for an internal management application; feature
      // owners tune per-query behavior when real data arrives.
      staleTime: 30_000,
      retry: 1,
      refetchOnWindowFocus: false,
    },
  },
})

export function AppProviders({ children }: PropsWithChildren) {
  return (
    <QueryClientProvider client={queryClient}>
      <AuthProvider>{children}</AuthProvider>
      <Toast.Provider />
    </QueryClientProvider>
  )
}
