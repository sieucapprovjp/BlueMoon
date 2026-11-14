import '@testing-library/jest-dom/vitest'
import { cleanup } from '@testing-library/react'
import { afterEach } from 'vitest'

// Vitest runs with `globals: false`, so React Testing Library cannot register
// its own auto-cleanup; unmount rendered trees between tests explicitly.
afterEach(() => {
  cleanup()
})
