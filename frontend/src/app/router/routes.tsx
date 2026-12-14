import { Navigate, type RouteObject } from 'react-router'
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
import { NotFoundPage } from '../pages/NotFoundPage'
import { ShellLayout } from '@/layouts/ShellLayout'
import {
  ResidentAuthBoundary,
  RequireResidentAuth,
} from '@/features/resident-account/ResidentRoutes'
import { ResidentActivatePage } from '@/features/resident-account/ResidentActivatePage'
import { ResidentLayout } from '@/features/resident-account/ResidentLayout'
import { ResidentLoginPage } from '@/features/resident-account/ResidentLoginPage'
import { ResidentPortalPage } from '@/features/resident-account/ResidentPortalPage'

// Route table composed by app/router (frontend.md). Feature owners expose
// their own route definitions and append them here in later milestones.
export function createRootRoutes(): RouteObject[] {
  return [
    ...publicAuthRoutes,
    {
      path: '/resident',
      element: <ResidentAuthBoundary />,
      children: [
        { path: 'login', element: <ResidentLoginPage /> },
        { path: 'activate', element: <ResidentActivatePage /> },
        {
          element: <RequireResidentAuth />,
          children: [
            {
              element: <ResidentLayout />,
              children: [{ index: true, element: <ResidentPortalPage /> }],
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
            { path: '/', element: <Navigate to="/apartments" replace /> },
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
  ]
}
