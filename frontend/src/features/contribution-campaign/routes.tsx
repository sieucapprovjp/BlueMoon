import type { RouteObject } from 'react-router'
import { CampaignFormPage } from './pages/CampaignFormPage'
import { CampaignListPage } from './pages/CampaignListPage'

// Paths are relative to the shared shell layout in app/router/routes.tsx.
export const campaignRoutes: RouteObject[] = [
  { path: 'contribution-campaigns', element: <CampaignListPage /> },
  { path: 'contribution-campaigns/new', element: <CampaignFormPage /> },
  { path: 'contribution-campaigns/:id/edit', element: <CampaignFormPage /> },
]
