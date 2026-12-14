import { fileURLToPath } from 'node:url'
import { defineConfig } from 'vitest/config'

// Unit tests for plain TypeScript: no Nuxt, no browser. They cover the code in utils/ and the
// composables. A composable that uses a Nuxt function (useRoute, useAsyncData) gets a stand-in from
// the test with vi.stubGlobal. The "~" alias is the same as in Nuxt.
export default defineConfig({
  resolve: {
    alias: { '~': fileURLToPath(new URL('.', import.meta.url)) },
  },
  test: {
    environment: 'node',
    include: ['tests/**/*.test.ts'],
  },
})
