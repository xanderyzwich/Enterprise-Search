# Code structure of the frontend

Rules for the code in `Frontend/`. Follow them for new code and for moves. Update the
[frontend README](../README.md) in the same commit. The rules marked **Lint** fail `npm run lint`,
so a wrong dependency cannot be merged. The others are for review.

## Layers

A call goes down this list, never up.

| Layer | Folder | Job |
|---|---|---|
| Pages and components | `pages/`, `components/` | Show data and handle clicks. |
| Composables | `composables/` | Load data and keep its state: loading, failed, latest answer. |
| API client | `api/` | The one place that knows the URLs. |
| Plain code | `utils/`, `types/` | Rules and types. No Vue, no Nuxt, no network. |

- **Components do not call the network. Composables do.** One typed client (`api/client.ts`) knows
  the URLs. A component gets its data from a composable and can be used on its own with `v-model`.
  **Lint:** no `$fetch`, `fetch`, `useFetch`, `useLazyFetch`, `useAsyncData` or `useLazyAsyncData` in
  `pages/`, `components/` or `app.vue`, and no import of `~/api/*`, `openapi-fetch` or `ofetch` there.
- **The client does not know what is above it.** **Lint:** `api/` may import only types from
  `composables/`, `components/`, `pages/` and `utils/`.
- **A composable does not import a component or a page.** **Lint.**
- **Plain code stays plain.** **Lint:** `utils/` does not import `vue`, `nuxt`, `#app`, `#imports`,
  `ofetch`, `openapi-fetch`, or the layers above it. Type imports are allowed. A rule that can be a plain
  function goes in `utils/`, where a unit test needs no setup (for example `fitVehicleToOptions`,
  `chipsFor`, `parseHighlight`).
- **The URL is the state of a search.** Filters, sort and page live in the URL, so back, refresh and a
  copied link work. `useSearchUrl` reads and writes them. Do not copy them into a store. A shared
  state that is not in the URL (for example a remembered vehicle) goes in a composable first. A store
  such as Pinia needs several states that pages share.

## Composables

- **Two kinds, named in the file's first comment.**
  - *Plain Vue* (`useVehicleOptions`, `useSuggestions`, `useWarehouseCheck`): import `ref`, `watch` and
    `computed` from `vue`, and the client from `~/api/client`. A unit test runs them with a fake client.
  - *Nuxt-bound* (`useSearch`, `useCategoryShortcuts`, `useSearchUrl`): use `useAsyncData`, `useRoute` or
    `useRouter`. A unit test gives `useSearch` and `useSearchUrl` stand-ins for the Nuxt functions
    (`vi.stubGlobal`). The end-to-end tests cover `useCategoryShortcuts` and the pages.
- **Latest answer wins.** A composable that can send two requests keeps a counter and ignores an
  answer that is not from the latest request. Cancel the old request when the API allows it.
- **A failure is a state, not a crash.** Return it (`failed`, `failure`, an empty list). Do not throw
  into the template.
- **Name:** `use` and what it gives (`useVehicleOptions`), one composable in one file.

## Components

- **Group by feature**, not by type: `components/search/` and `components/results/`. `components/ui/`
  holds the shadcn-vue components and is not edited by hand. The folder is not part of the component
  name (`pathPrefix: false`): `components/search/VehicleFields.vue` is `<VehicleFields>`.
- **Order of preference:** the browser's own element, then shadcn-vue, then a custom component.
- **Never `v-html`.** Show text from the API as text. `HighlightedText` shows the marked words.
- **Props down, events up.** A reusable field uses `defineModel`.
- **Test hooks** are `data-testid` attributes (see the README), not CSS classes.

## Imports

- **Our own code is imported explicitly.** `nuxt.config.ts` sets `imports: { scan: false }`, so
  `utils/` and `composables/` are not auto-imported. A missing import is a type error. Vue and Nuxt
  functions (`ref`, `computed`, `useRoute`) and components are still automatic.
- **Order:** our own modules (`~/`), then libraries. Sort each group by path. Type imports use
  `import type`. This is the same rule as in the API (this project first), and it is for review.
- **Use `~/` for our own modules**, never `../`.

## Types

- `types/api.generated.ts` is written by `scripts/generate-types.sh` from `API/openapi.json`. Do not
  edit it. A change in the API contract shows up here as a compile error.
- `types/api.ts` gives the generated types short names. Use those names in code.
- Same words as the API: `dto` is data passed in or out, `entity` is stored data. The frontend has
  only the first kind, so it has no folder for it.

## Tests

- **Unit tests** (`npm test`) are in `tests/`, in the folder that matches the source. They run in
  Node. Test the plain code and the composables. Replace the API client with
  `vi.mock('~/api/client')`, and use fake timers for a pause. Give a Nuxt-bound composable stand-ins
  for `useRoute`, `useRouter` or `useAsyncData` with `vi.stubGlobal`.
- **Fake API answers are typed.** Build them with the builders in `tests/helpers/api.ts`, which take the
  generated types, so a contract change breaks the test at compile time.
- **Test the hard cases:** answers in the wrong order, a failure, an empty answer. Check that a test can
  fail: remove the guard it tests and see it go red.
- **End-to-end tests** (`npm run e2e`) are in `tests/e2e/`. They run in a real browser against the
  running system. They are not part of CI.
- A behavior change comes with a test. A restructure changes no behavior: run the end-to-end tests
  before and after.

## Style

- **Language:** TypeScript. Vue single-file components with `<script setup lang="ts">`.
- **ESLint** (`npm run lint`) and **Stylelint** must pass with no errors before a commit.
- **Comments** say why, in simple English: short sentences, active voice. The first comment of a file
  says what it is for.
- **Move, do not rewrite.** A restructure is a pure move (`git mv`) with the imports fixed. After a
  scripted move, check for unused imports.
