import axios, { type AxiosInstance } from 'axios'

// The shared API boundary. `baseURL` must stay an origin-only value taken
// from the repository-root .env (docs/development/setup.md): application
// calls append /api/v1/... and the health probe uses /health.
export const apiClient: AxiosInstance = axios.create({
  baseURL: import.meta.env.VITE_API_ORIGIN,
})
