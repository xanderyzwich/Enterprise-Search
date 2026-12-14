import { defineConfig } from '@playwright/test'

// End-to-end tests: a real browser against the running system. Start the system first (./run.sh in
// the repository root), then run `npm run e2e`. They are not part of CI, because CI does not
// start the whole stack.
//
//   E2E_BASE_URL   where the frontend is (default http://localhost:3000)
//   E2E_CHROMIUM   path of a Chromium or Chrome to use, when Playwright's own browser is not installed
export default defineConfig({
  testDir: 'tests/e2e',
  timeout: 30_000,
  expect: { timeout: 10_000 },
  fullyParallel: true,
  workers: 3,
  reporter: 'list',
  use: {
    baseURL: process.env.E2E_BASE_URL ?? 'http://localhost:3000',
    launchOptions: process.env.E2E_CHROMIUM
      ? { executablePath: process.env.E2E_CHROMIUM, args: ['--no-sandbox'] }
      : {},
  },
})
