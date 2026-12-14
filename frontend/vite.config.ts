/// <reference types="vitest/config" />
import { fileURLToPath } from 'node:url'
import react from '@vitejs/plugin-react'
import { defineConfig, loadEnv } from 'vite'
import tailwindcss from '@tailwindcss/vite'

const srcDir = fileURLToPath(new URL('./src', import.meta.url))
const repoRoot = fileURLToPath(new URL('..', import.meta.url))

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, repoRoot, '')
  const port = Number(env.FRONTEND_PORT) || 5173

  return {
    plugins: [react(), tailwindcss()],
    // The shared root .env defines VITE_API_ORIGIN and FRONTEND_PORT.
    envDir: repoRoot,
    resolve: {
      alias: {
        '@': srcDir,
      },
    },
    server: {
      // Frontend port contract with the backend CORS allowlist (FRONTEND_ORIGIN).
      // A busy port must fail clearly instead of silently changing the origin.
      port,
      strictPort: true,
    },
    preview: {
      // Serving a production build must use the same origin contract.
      port,
      strictPort: true,
    },
    test: {
      environment: 'jsdom',
      globals: false,
      setupFiles: ['./src/test/setup.ts'],
      css: false,
      // Browser end-to-end specs run with Playwright (`npm run test:e2e`), not Vitest.
      exclude: ['**/node_modules/**', '**/dist/**', 'e2e/**'],
      // jsdom + HeroUI interaction tests exceed the 5 s default when workers run in parallel.
      testTimeout: 15000,
    },
  }
})
