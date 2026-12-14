import type { RouteObject } from 'react-router'
import { lazyPage } from '@/lib/router/lazyPage'

// Paths are relative to the shared shell layout in app/router/routes.tsx.
export const campaignRoutes: RouteObject[] = [
  {
    path: 'contribution-campaigns',
    ...lazyPage(() => import('./pages/CampaignListPage').then((m) => m.CampaignListPage)),
  },
  {
    path: 'contribution-campaigns/new',
    ...lazyPage(() => import('./pages/CampaignFormPage').then((m) => m.CampaignFormPage)),
  },
  {
    path: 'contribution-campaigns/:id/edit',
    ...lazyPage(() => import('./pages/CampaignFormPage').then((m) => m.CampaignFormPage)),
  },
]
