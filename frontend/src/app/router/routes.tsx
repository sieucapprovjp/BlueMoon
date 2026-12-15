import type { RouteObject } from 'react-router'
import { accountRoutes } from '@/features/account/routes'
import { apartmentRoutes } from '@/features/apartment/routes'
import { RequireAuth } from '@/features/auth/components/RequireAuth'
import { publicAuthRoutes } from '@/features/auth/routes'
import { billingRoutes } from '@/features/billing/routes'
import { campaignRoutes } from '@/features/contribution-campaign/routes'
import { contributionReceiptRoutes } from '@/features/contribution-receipt/routes'
import { feeRateRoutes } from '@/features/fee-rate/routes'
import { householdRoutes } from '@/features/household/routes'
import { parkingFeeRoutes } from '@/features/parking-fee/routes'
import { paymentReceiptRoutes } from '@/features/payment-receipt/routes'
import { personRoutes } from '@/features/person/routes'
import { statisticsRoutes } from '@/features/statistics/routes'
import { temporaryRecordRoutes } from '@/features/temporary-record/routes'
import { utilityChargeRoutes } from '@/features/utility-charge/routes'
import { vehicleRoutes } from '@/features/vehicle/routes'
import { lazyPage } from '@/lib/router/lazyPage'
import { NotFoundPage } from '../pages/NotFoundPage'
import { RouteErrorPage } from '../pages/RouteErrorPage'
import { ShellLayout } from '@/layouts/ShellLayout'
import { OverviewPage } from '@/features/dashboard/pages/OverviewPage'
import {
  ResidentAuthBoundary,
  RequireResidentAuth,
} from '@/features/resident-account/ResidentRoutes'
import { ResidentLayout } from '@/features/resident-account/ResidentLayout'

// Route table composed by app/router (frontend.md). Feature owners expose
// their own route definitions and append them here in later milestones.
export function createRootRoutes(): RouteObject[] {
  return [
    ...publicAuthRoutes,
    {
      path: '/resident',
      element: <ResidentAuthBoundary />,
      children: [
        {
          path: 'login',
          ...lazyPage(() =>
            import('@/features/resident-account/ResidentLoginPage').then(
              (m) => m.ResidentLoginPage,
            ),
          ),
        },
        {
          path: 'activate',
          ...lazyPage(() =>
            import('@/features/resident-account/ResidentActivatePage').then(
              (m) => m.ResidentActivatePage,
            ),
          ),
        },
        {
          element: <RequireResidentAuth />,
          children: [
            {
              element: <ResidentLayout />,
              children: [
                {
                  index: true,
                  ...lazyPage(() =>
                    import('@/features/resident-account/ResidentPortalPage').then(
                      (m) => m.ResidentPortalPage,
                    ),
                  ),
                },
              ],
            },
          ],
        },
      ],
    },
    {
      // A6: every product route requires a signed-in session.
      element: <RequireAuth />,
      children: [
        {
          element: <ShellLayout />,
          children: [
            {
              // Failed page loads render here, inside the shell, instead of the router default.
              errorElement: <RouteErrorPage />,
              children: [
                // Role-aware overview at the root (year-to-date statistics).
                { path: '/', element: <OverviewPage /> },
                ...apartmentRoutes,
                ...personRoutes,
                ...householdRoutes,
                ...accountRoutes,
                ...temporaryRecordRoutes,
                ...feeRateRoutes,
                ...campaignRoutes,
                ...billingRoutes,
                ...vehicleRoutes,
                ...parkingFeeRoutes,
                ...utilityChargeRoutes,
                ...paymentReceiptRoutes,
                ...contributionReceiptRoutes,
                ...statisticsRoutes,
                { path: '*', element: <NotFoundPage /> },
              ],
            },
          ],
        },
      ],
    },
  ]
}
