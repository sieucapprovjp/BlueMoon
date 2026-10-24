/// <reference types="vite/client" />

interface ImportMetaEnv {
  /** API origin loaded from the repository-root .env (origin only, no trailing slash). */
  readonly VITE_API_ORIGIN?: string
  /** Development server port from the repository-root .env. */
  readonly FRONTEND_PORT?: string
}

interface ImportMeta {
  readonly env: ImportMetaEnv
}
