import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { archivePerson, restorePerson } from '../api/people'
import type { Person } from '../types/person'
import { PersonStatusDialog } from './PersonStatusDialog'

vi.mock('../api/people', () => ({
  listPeople: vi.fn(),
  getPerson: vi.fn(),
  createPerson: vi.fn(),
  updatePerson: vi.fn(),
  archivePerson: vi.fn(),
  restorePerson: vi.fn(),
}))

const person: Person = {
  id: 'person-1',
  fullName: 'Nguyen Van A',
  createdAt: '2026-11-22T00:00:00Z',
  updatedAt: '2026-11-22T00:00:00Z',
  archivedAt: null,
}

function renderDialog(action: 'archive' | 'restore') {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  })

  render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter>
        <PersonStatusDialog person={person} action={action} />
      </MemoryRouter>
    </QueryClientProvider>,
  )

  return { queryClient }
}

beforeEach(() => {
  vi.clearAllMocks()
})

describe('PersonStatusDialog', () => {
  it('asks for confirmation before archiving', async () => {
    renderDialog('archive')

    await userEvent.click(screen.getByRole('button', { name: 'Lưu trữ cư dân Nguyen Van A' }))

    expect(
      await screen.findByRole('heading', { name: 'Lưu trữ cư dân Nguyen Van A?' }),
    ).toBeInTheDocument()
    expect(archivePerson).not.toHaveBeenCalled()
  })

  it('archives the person and refreshes the list after confirmation', async () => {
    vi.mocked(archivePerson).mockResolvedValueOnce({
      ...person,
      archivedAt: '2026-11-22T02:00:00Z',
    })
    const { queryClient } = renderDialog('archive')
    const invalidate = vi.spyOn(queryClient, 'invalidateQueries')

    await userEvent.click(screen.getByRole('button', { name: 'Lưu trữ cư dân Nguyen Van A' }))
    await userEvent.click(await screen.findByRole('button', { name: 'Lưu trữ' }))

    expect(archivePerson).toHaveBeenCalledWith('person-1')
    expect(invalidate).toHaveBeenCalledWith({ queryKey: ['person'] })
  })

  it('asks for confirmation before restoring', async () => {
    renderDialog('restore')

    await userEvent.click(screen.getByRole('button', { name: 'Khôi phục cư dân Nguyen Van A' }))

    expect(
      await screen.findByRole('heading', { name: 'Khôi phục cư dân Nguyen Van A?' }),
    ).toBeInTheDocument()
    expect(restorePerson).not.toHaveBeenCalled()
  })

  it('restores the person and refreshes the list after confirmation', async () => {
    vi.mocked(restorePerson).mockResolvedValueOnce({ ...person, archivedAt: null })
    const { queryClient } = renderDialog('restore')
    const invalidate = vi.spyOn(queryClient, 'invalidateQueries')

    await userEvent.click(screen.getByRole('button', { name: 'Khôi phục cư dân Nguyen Van A' }))
    await userEvent.click(await screen.findByRole('button', { name: 'Khôi phục' }))

    expect(restorePerson).toHaveBeenCalledWith('person-1')
    expect(invalidate).toHaveBeenCalledWith({ queryKey: ['person'] })
  })

  it('can be cancelled without calling the API', async () => {
    renderDialog('archive')

    await userEvent.click(screen.getByRole('button', { name: 'Lưu trữ cư dân Nguyen Van A' }))
    await userEvent.click(await screen.findByRole('button', { name: 'Hủy' }))

    expect(archivePerson).not.toHaveBeenCalled()
  })
})
