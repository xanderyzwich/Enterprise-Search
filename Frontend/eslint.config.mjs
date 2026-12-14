// @nuxt/eslint generates the base configuration (Vue, TypeScript, Nuxt conventions)
// into .nuxt when Nuxt prepares the project (npm install or nuxt prepare).
import withNuxt from './.nuxt/eslint.config.mjs'

// The layers, from the top: pages and components, composables, the API client, plain code
// (utils, types). A call goes down only. docs/code-structure.md explains each rule; these
// blocks make the import rules fail the lint, so a wrong dependency cannot be merged.
const layer = (files, patterns, message) => ({
  files,
  rules: {
    '@typescript-eslint/no-restricted-imports': ['error', {
      patterns: patterns.map(pattern => ({ group: [pattern], message, allowTypeImports: true })),
    }],
  },
})

const UI = ['pages/**', 'components/**', 'app.vue']

export default withNuxt(
  // components/ui holds shadcn-vue components, copied in by `npx shadcn-vue@2.7.0 add <name>`.
  // They are vendored code: re-adding a component overwrites it, so it is not linted.
  // types/api.generated.ts is written by scripts/generate-types.sh from API/openapi.json.
  { ignores: ['components/ui/**', 'types/api.generated.ts'] },

  // Pages and components do not call the network. Composables do.
  {
    files: UI,
    rules: {
      'no-restricted-syntax': ['error', {
        selector: 'CallExpression[callee.name=/^(\\$fetch|fetch|useFetch|useLazyFetch|useAsyncData|useLazyAsyncData)$/]',
        message: 'Components and pages do not call the network. Use a composable (composables/) instead.',
      }],
    },
  },
  layer(UI, ['~/api/*', 'openapi-fetch', 'ofetch'],
    'Components and pages do not use the API client. Use a composable (composables/) instead.'),

  // The API client knows the URLs and nothing above it.
  layer(['api/**'], ['~/composables/*', '~/components/*', '~/pages/*', '~/utils/*'],
    'The API client is below composables, components and pages and may use only types.'),

  // Composables load data and keep state. They do not know about components or pages.
  layer(['composables/**'], ['~/components/*', '~/pages/*'],
    'A composable does not import a component or a page: the call goes down, never up.'),

  // Plain code has no Vue, no Nuxt and no network, so a unit test needs nothing else.
  layer(['utils/**'], ['~/api/*', '~/composables/*', '~/components/*', '~/pages/*', 'vue', 'nuxt/*', '#app', '#imports', 'ofetch', 'openapi-fetch'],
    'utils/ is plain TypeScript: no Vue, no Nuxt and no network. Types are allowed.'),
)
