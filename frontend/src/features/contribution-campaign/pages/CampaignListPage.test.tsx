import { screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { renderRoute } from '@/test/renderRoute'
import { activateCampaign, closeCampaign, listCampaigns } from '../api/campaigns'
import type { CampaignListResponse } from '../types/campaign'
import { CampaignListPage } from './CampaignListPage'

vi.mock('../api/campaigns', () => ({
  listCampaigns: vi.fn(),
  getCampaign: vi.fn(),
  createCampaign: vi.fn(),
  updateCampaign: vi.fn(),
  activateCampaign: vi.fn(),
  closeCampaign: vi.fn(),
  cancelCampaign: vi.fn(),
}))

const mockedList = vi.mocked(listCampaigns)

function result(overrides: Partial<CampaignListResponse> = {}): CampaignListResponse {
  return {
    items: [
      {
        id: 'campaign-1',
        name: 'Quỹ vì người nghèo',
        description: 'Ủng hộ',
        startDate: '2027-01-01',
        endDate: '2027-03-31',
        targetAmount: 50000000,
        suggestedAmount: 100000,
        status: 'DRAFT',
        createdAt: '2026-12-12T00:00:00Z',
        updatedAt: '2026-12-12T00:00:00Z',
      },
      {
        id: 'campaign-2',
        name: 'Quỹ vì biển đảo',
        startDate: '2027-02-01',
        endDate: '2027-04-30',
        status: 'ACTIVE',
        createdAt: '2026-12-12T00:00:00Z',
        updatedAt: '2026-12-12T00:00:00Z',
      },
    ],
    page: 0,
    size: 20,
    totalElements: 2,
    totalPages: 1,
    ...overrides,
  }
}

function renderPage() {
  return renderRoute(
    [{ path: '/contribution-campaigns', element: <CampaignListPage /> }],
    '/contribution-campaigns',
  )
}

beforeEach(() => {
  vi.clearAllMocks()
  mockedList.mockResolvedValue(result())
})

describe('CampaignListPage', () => {
  it('lists campaigns with statuses, amounts, and the draft edit link', async () => {
    renderPage()

    expect(await screen.findByText('Quỹ vì người nghèo')).toBeInTheDocument()
    expect(screen.getAllByText('Bản nháp').length).toBeGreaterThan(0)
    expect(screen.getAllByText('Đang diễn ra').length).toBeGreaterThan(0)
    expect(screen.getByText('50.000.000 đ')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Sửa' })).toHaveAttribute(
      'href',
      '/contribution-campaigns/campaign-1/edit',
    )
  })

  it('activates a draft campaign through the confirmation dialog', async () => {
    vi.mocked(activateCampaign).mockResolvedValueOnce({
      ...result().items[0]!,
      status: 'ACTIVE',
    })

    renderPage()
    await screen.findByText('Quỹ vì người nghèo')
    await userEvent.click(screen.getByRole('button', { name: 'Kích hoạt đợt Quỹ vì người nghèo' }))
    await userEvent.click(await screen.findByRole('button', { name: 'Kích hoạt' }))

    expect(activateCampaign).toHaveBeenCalledWith('campaign-1')
  })

  it('closes an active campaign through the confirmation dialog', async () => {
    vi.mocked(closeCampaign).mockResolvedValueOnce({
      ...result().items[1]!,
      status: 'CLOSED',
    })

    renderPage()
    await screen.findByText('Quỹ vì biển đảo')
    await userEvent.click(screen.getByRole('button', { name: 'Đóng đợt Quỹ vì biển đảo' }))
    await userEvent.click(await screen.findByRole('button', { name: 'Đóng đợt' }))

    expect(closeCampaign).toHaveBeenCalledWith('campaign-2')
  })
})
