import { apiClient } from './client'

export interface HealthStatus {
  status: string
}

// The only documented endpoint in contracts/openapi.yaml so far.
export async function getHealth(): Promise<HealthStatus> {
  const response = await apiClient.get<HealthStatus>('/health', {
    headers: { Accept: 'application/json' },
  })
  return response.data
}
