import { defineConfig, devices } from '@playwright/test'

// Browser end-to-end tests run against a live stack (see docs/development/testing_strategy.md):
// `docker compose --profile app up -d --build --wait` from the repository root.
export default defineConfig({
  testDir: './e2e',
  // The journeys share one signed-in administrator, so they run in order in a single worker.
  fullyParallel: false,
  workers: 1,
  retries: process.env.CI ? 1 : 0,
  reporter: process.env.CI ? [['list'], ['html', { open: 'never' }]] : 'list',
  use: {
    baseURL: process.env.E2E_BASE_URL ?? 'http://localhost:5173',
    trace: 'retain-on-failure',
  },
  projects: [{ name: 'chromium', use: { ...devices['Desktop Chrome'] } }],
})
