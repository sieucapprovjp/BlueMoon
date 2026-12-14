import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ResidentAccountInvitation } from './ResidentAccountInvitation'

const api = vi.hoisted(() => ({
  getHouseholdResidentAccount: vi.fn(),
  inviteHouseholdRepresentative: vi.fn(),
}))

vi.mock('./api', () => api)

function renderInvitation(status: 'NOT_INVITED' | 'PENDING_ACTIVATION' | 'ACTIVE') {
  api.getHouseholdResidentAccount.mockResolvedValue({
    householdId: 'household-1',
    representativeName: 'Nguyễn Văn An',
    email: 'resident@example.invalid',
    status,
  })

  return render(
    <QueryClientProvider
      client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}
    >
      <ResidentAccountInvitation householdId="household-1" />
    </QueryClientProvider>,
  )
}

describe('ResidentAccountInvitation', () => {
  beforeEach(() => {
    vi.clearAllMocks()
  })

  it('lets staff invite the current representative and refreshes the account status', async () => {
    api.inviteHouseholdRepresentative.mockResolvedValue({
      householdId: 'household-1',
      email: 'resident@example.invalid',
      status: 'PENDING_ACTIVATION',
      activationEmailSent: true,
    })
    const user = userEvent.setup()
    renderInvitation('NOT_INVITED')

    await user.click(await screen.findByRole('button', { name: 'Gửi lời mời tài khoản cư dân' }))

    await waitFor(() =>
      expect(api.inviteHouseholdRepresentative).toHaveBeenCalledWith('household-1'),
    )
  })

  it('does not offer another invitation for an active account', async () => {
    renderInvitation('ACTIVE')

    expect(await screen.findByText('Đang hoạt động')).toBeInTheDocument()
    expect(screen.queryByRole('button')).not.toBeInTheDocument()
  })
})
