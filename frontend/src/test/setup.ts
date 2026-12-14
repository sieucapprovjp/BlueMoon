import '@testing-library/jest-dom/vitest'
import { cleanup, configure } from '@testing-library/react'
import { afterEach } from 'vitest'

// Rendering HeroUI tables in jsdom can exceed the 1 s default while workers run in parallel.
configure({ asyncUtilTimeout: 5000 })

// Vitest runs with `globals: false`, so React Testing Library cannot register
// its own auto-cleanup; unmount rendered trees between tests explicitly.
afterEach(() => {
  cleanup()
})
