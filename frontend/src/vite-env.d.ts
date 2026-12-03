/// <reference types="vite/client" />
/// <reference types="vite-plugin-pwa/client" />

interface ImportMetaEnv {
  readonly VITE_API_BASE_URL?: string
  readonly VITE_WS_URL?: string
  readonly VITE_ENABLE_MOCKS?: string
  readonly VITE_BACKEND_URL?: string
  readonly VITE_ENABLE_GOOGLE_LOGIN?: string
}

interface ImportMeta {
  readonly env: ImportMetaEnv
}
