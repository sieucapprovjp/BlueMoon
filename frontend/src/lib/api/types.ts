// frontend/src/lib/api/types.ts

export interface PageMetadata {
  page: number
  size: number
  totalElements: number
  totalPages: number
}

export interface PaginatedResponse<T> {
  items: T[]
  page: PageMetadata
}
