// Single-page app: no server-side rendering. The browser only ever calls /api/...
//  - in development, Nuxt's dev server proxies /api to the API (API_URL);
//  - when deployed, nginx does the same (see the Dockerfile).
// The /api prefix is removed before the request reaches the API.
const apiUrl = process.env.API_URL || 'http://localhost:8080'

export default defineNuxtConfig({
  compatibilityDate: '2025-07-15',
  ssr: false,
  devtools: { enabled: false },
  modules: ['@nuxt/eslint'],
  telemetry: false,
  nitro: {
    devProxy: {
      '/api': { target: apiUrl, changeOrigin: true },
    },
  },
})
