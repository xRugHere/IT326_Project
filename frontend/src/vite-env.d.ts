// Need this to accept .png imports

/// <reference types="vite/client" />

interface ImportMetaEnv {
  readonly VITE_API_URL?: string // the backend's address, see api.ts
}
