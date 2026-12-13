import type { RouteObject } from 'react-router'
import { StatisticsPage } from './pages/StatisticsPage'

// Paths are relative to the shared shell layout in app/router/routes.tsx.
export const statisticsRoutes: RouteObject[] = [{ path: 'statistics', element: <StatisticsPage /> }]
