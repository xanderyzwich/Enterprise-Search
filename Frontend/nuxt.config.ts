import tailwindcss from '@tailwindcss/vite'

// Single-page app: no server-side rendering. The browser only ever calls /api/...
//  - in development, Nuxt's dev server proxies /api to the API (API_URL);
//  - when deployed, nginx does the same (see the Dockerfile).
// The /api prefix is removed before the request reaches the API.
const apiUrl = process.env.API_URL || 'http://localhost:8080'

export default defineNuxtConfig({
  compatibilityDate: '2025-07-15',
  ssr: false,
  devtools: { enabled: false },
  modules: ['@nuxt/eslint', 'shadcn-nuxt'],
  css: ['~/assets/css/tailwind.css'],
  // Our own utils/ and composables/ are imported explicitly, so a dependency is visible in the file
  // and lint can check the direction of the layers. Vue and Nuxt functions are still automatic.
  imports: { scan: false },
  // Components are grouped by feature in folders. The folder is not part of the component name:
  // components/search/VehicleFields.vue is <VehicleFields>. The shadcn components in ui/ are
  // registered by the shadcn module below.
  components: [{ path: '~/components', pathPrefix: false, ignore: ['ui/**'] }],
  vite: {
    plugins: [tailwindcss()],
  },
  // shadcn-vue components are copied into components/ui by `npx shadcn-vue@2.7.0 add <name>`.
  shadcn: {
    prefix: '',
    componentDir: './components/ui',
  },
  telemetry: false,
  // devProxy is a documented Nitro option that the Nuxt config type does not list, so the
  // object is typed loosely. Remove the cast when `nuxt typecheck` accepts it without.
  nitro: {
    devProxy: {
      '/api': { target: apiUrl, changeOrigin: true },
    },
  } as Record<string, unknown>,
})
