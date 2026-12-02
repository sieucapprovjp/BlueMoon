import { describe, expect, it, vi } from 'vitest'
import { apiClient } from '@/lib/api/client'
import {
  archivePerson,
  createPerson,
  getPerson,
  listPeople,
  restorePerson,
  updatePerson,
} from './people'

vi.mock('@/lib/api/client', () => ({
  apiClient: {
    get: vi.fn(),
    post: vi.fn(),
    patch: vi.fn(),
  },
}))

const mockedClient = vi.mocked(apiClient)

describe('people api', () => {
  it('sends pagination, sort and only populated filters', async () => {
    mockedClient.get.mockResolvedValueOnce({ data: { items: [], page: { page: 0 } } })

    await listPeople({
      page: 1,
      size: 20,
      q: ' nguyen ',
      nationalId: '001092001234',
      status: 'ACTIVE',
    })

    expect(mockedClient.get).toHaveBeenCalledWith('/api/v1/people', {
      params: {
        page: 1,
        size: 20,
        sort: 'fullName,asc',
        q: 'nguyen',
        nationalId: '001092001234',
        status: 'ACTIVE',
      },
    })
  })

  it('omits blank filters and uses default sort', async () => {
    mockedClient.get.mockResolvedValueOnce({ data: { items: [], page: { page: 0 } } })

    await listPeople({ page: 0, size: 20, q: '   ' })

    expect(mockedClient.get).toHaveBeenCalledWith('/api/v1/people', {
      params: { page: 0, size: 20, sort: 'fullName,asc' },
    })
  })

  it('reads one person by id', async () => {
    const person = { id: 'person-1' }
    mockedClient.get.mockResolvedValueOnce({ data: person })

    await expect(getPerson('person-1')).resolves.toBe(person)
    expect(mockedClient.get).toHaveBeenCalledWith('/api/v1/people/person-1')
  })

  it('creates a person', async () => {
    const created = { id: 'person-2' }
    mockedClient.post.mockResolvedValueOnce({ data: created })
    const body = {
      fullName: 'Nguyen Van A',
      gender: 'MALE' as const,
      nationalId: '001092001234',
      phone: null,
      email: null,
    }

    await expect(createPerson(body)).resolves.toBe(created)
    expect(mockedClient.post).toHaveBeenCalledWith('/api/v1/people', body)
  })

  it('updates a person with PATCH', async () => {
    const updated = { id: 'person-1' }
    mockedClient.patch.mockResolvedValueOnce({ data: updated })
    const body = {
      fullName: 'Nguyen Van B',
      gender: null,
      phone: null,
      email: null,
      nationalId: null,
    }

    await expect(updatePerson('person-1', body)).resolves.toBe(updated)
    expect(mockedClient.patch).toHaveBeenCalledWith('/api/v1/people/person-1', body)
  })

  it('archives a person through the documented operation', async () => {
    const archived = { id: 'person-1', archivedAt: '2026-11-22T00:00:00Z' }
    mockedClient.post.mockResolvedValueOnce({ data: archived })

    await expect(archivePerson('person-1')).resolves.toBe(archived)
    expect(mockedClient.post).toHaveBeenCalledWith('/api/v1/people/person-1/archive')
  })

  it('restores an archived person through the documented operation', async () => {
    const restored = { id: 'person-1' }
    mockedClient.post.mockResolvedValueOnce({ data: restored })

    await expect(restorePerson('person-1')).resolves.toBe(restored)
    expect(mockedClient.post).toHaveBeenCalledWith('/api/v1/people/person-1/restore')
  })
})
