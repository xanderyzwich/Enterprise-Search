# Frontend

Single-page search application. Vue 3 with Nuxt 3.21 in SPA mode (`ssr: false`).

## The screens

| Route | What it shows |
|---|---|
| `/` | The search form (text, and an optional vehicle) and shortcuts to the largest categories |
| `/search` | Filters with counts on the left, one wide card for each part on the right |

A card shows these things:

- the part name, with the matches marked
- the part number, the brand and an OEM or aftermarket badge
- the price and the stock here
- a "Fits your 2015 Honda Civic" or "Universal fit" tag
- a "Check warehouse inventory" button

The button opens a dialog. The dialog loads the warehouse count when it opens.

- **The URL is the state.** `/search?q=brake+pads&make=Honda&year=2015&brand=Calloway+Parts&sort=price-asc&page=2`.
  Back, refresh and a copied link all work. The URL rules are in `utils/search-params.ts`.
- **Filters** come from the facets of the current results: only values that exist, with
  counts. A chosen value stays in the list so it can be unchosen. Long lists show eight values
  and "Show all". Price ranges are single choice; the other filters allow several values.
- **Vehicle:** make, model and engine are dropdowns filled by the API, from the top down. Every make
  is listed. The models are those of the make, and the engines those of the make and model. The model
  and engine lists stay disabled until the list above has a choice. Changing a choice clears the ones
  below it. A model year of four digits narrows all the lists. If the lists cannot load, the form says
  so and you can still search.
- **Model year** accepts only four digits (the box removes other characters, and the browser
  refuses a shorter year).
- **Type-ahead** on the search box: categories, brands and parts, 100 ms after typing stops. With
  the list open, the first line is highlighted. Enter picks it, and the arrow keys move. Escape closes
  the list and keeps the text, and Enter then searches that text. Clicking a suggestion searches for
  it. If the request fails, the box works as a plain text box.
- **States:** loading skeletons, no results (with "Clear filters" and "Remove vehicle"), and a
  failure alert. A 503 from the API shows its message and "Try again".

## Hooks for tests

Tests find elements by `data-testid`, so styling changes do not break them.

- `search-results`: the one container of the results area. It holds the loading skeletons, the
  "No parts found" message or the list of cards. It sets `aria-busy` while a search runs.
- `part-card`: one card. It also has `data-sku-code` with the part number.

For example, `search-results` containing five `part-card` elements means five parts are shown.

## API types

The API types come from the API, so they cannot drift. `API/openapi.json` is turned into
`types/api.generated.ts` by `scripts/generate-types.sh` (`npm run api:types`). Do not edit the
generated file. `types/api.ts` gives the types the short names the pages use (`SearchItem`,
`SearchResponse` and so on). To change a type, change the Java record and run
`./sync-api-types.sh` in the repository root. CI fails when the generated file is out of date.

## Code structure

| Folder | Holds |
|---|---|
| `pages/` | The two screens: `index.vue` (the search form) and `search.vue` (filters and results) |
| `components/search/`, `components/results/` | Our components, by feature. `components/ui/` is shadcn-vue (vendored) |
| `composables/` | Loading and state: `useSearch`, `useSearchUrl`, `useSuggestions`, `useVehicleOptions`, `useWarehouseCheck`, `useCategoryShortcuts` |
| `api/client.ts` | The one typed client, the only place with URLs |
| `utils/`, `types/` | Plain code (URL rules, filter chips, highlight parsing, notice text) and the API types |
| `tests/` | `utils/`, `composables/` and `api/` (unit), `e2e/` (browser), `helpers/` (typed fake answers) |
| `lib/`, `assets/css/` | The shadcn-vue helper and the styles |
| `scripts/`, `Dockerfile`, `nginx.conf.template` | Run, build and the proxy of the container |

The layers, the import rules, the composable and test rules are in
[docs/code-structure.md](docs/code-structure.md). The import rules between layers fail the lint,
so a component cannot call the network and plain code in `utils/` cannot import Vue.

## How the UI is built

Order of preference: the browser's own elements first, then shadcn-vue, and a custom component
only when neither fits.

- **Native HTML:** the form and its validation, `<select>` for sorting, and `<details>` with
  checkboxes or radios for the filters. The warehouse count uses `<dialog>`, which brings focus
  handling, the Escape key and the backdrop.
- **shadcn-vue** (Tailwind 4) for styled building blocks: `Button`, `Input`, `Label`, `Badge`,
  `Card`, `Alert`, `Skeleton`, `NativeSelect` and `Combobox`. `NativeSelect` is a styled `<select>`.
  `Combobox` is the type-ahead list: a native `<datalist>` cannot group lines or match part numbers. They live in `components/ui`. Add one with
  `npx shadcn-vue@2.7.0 add <name>`. Use that exact version: the newest CLI needs a newer Node
  than 22.12. These files are vendored, so lint skips them.
- **The theme** is an amber terminal look: dark colours as tokens in `assets/css/tailwind.css`, and the font IBM Plex
  Mono from the npm package `@fontsource/ibm-plex-mono` (the app makes no request to a font service). The
  [documentation site](../site/README.md) uses the same tokens, written in `site/styles/site.css`, and the same top
  bar (a status strip and a shell prompt with the links), which is the header in `app.vue`. Change both or neither. Colours in a component come from the tokens, so a theme change needs no edit there. The part highlight and
  the in-stock text are the exceptions: they have their own amber and green for the dark background.
- **Our components** are page parts, not a UI kit. They are grouped by feature in folders:
  `components/search/` (the form and its fields), `components/results/` (the cards, the filters and the
  warehouse dialog) and `components/ui/` (shadcn). The folder is not part of the name:
  `components/search/VehicleFields.vue` is `<VehicleFields>` (`pathPrefix: false` in `nuxt.config.ts`).
  - `SearchTextField`: the search text with its label and type-ahead. It gets its suggestions from
    `useSuggestions`.
  - `VehicleFields`: year, make, model and engine. It gets its lists from `useVehicleOptions`.
  - `SearchForm`: holds the two above in a form and emits the values. Either one can be used on its
    own elsewhere, with `v-model`.
  - `PartCard`, `FilterPanel` and `WarehouseDialog`.
- Highlights from the API are shown by `HighlightedText`, which builds text nodes and `<mark>`
  elements. The frontend never uses `v-html`, so text from the API cannot add an element to the page,
  whatever the API sends. `utils/highlight.ts` reads the `<mark>` tags and decodes the escaped text.

Not built yet: a part detail page, and the alternatives of a part.

The frontend calls only the API in [API](../API/README.md). It never contacts
Elasticsearch.

## How the frontend reaches the API

Components do not call the network. Composables do, and one typed client knows the URLs:

| Layer | Folder | Rule |
|---|---|---|
| Pages and components | `pages/`, `components/` | Show data and handle clicks. No request code. |
| Composables | `composables/` | Load data and keep its state: loading, failed, latest answer. |
| API client | `api/client.ts` | The only place with URLs. Typed from the OpenAPI description. |
| Plain code | `utils/`, `types/` | Rules with no Vue and no network. Easy to test. |

A call goes down this list, never up. The client is `openapi-fetch` on the generated
`types/api.generated.ts`. A wrong path, a wrong parameter name or a wrong parameter type is a compile
error, and it fails when the API changes. An error answer becomes an `ApiError` with the status and the
problem body (RFC 9457). A failed connection is not wrapped: it has no status.

The composables are `useVehicleOptions`, `useSuggestions` and `useWarehouseCheck`. They use only Vue and
our own modules, so a unit test runs them with a fake client. `useSearch`, `useCategoryShortcuts` and
`useSearchUrl` use Nuxt's data fetching or the router and belong to a page. A unit test gives `useSearch` and
`useSearchUrl` stand-ins for the Nuxt functions (`vi.stubGlobal`). `useCategoryShortcuts` and the pages are covered by
the end-to-end tests.

`useSearchUrl` holds the search parameters. They are read from the URL, and a change pushes a new URL.
The pages keep only layout and wiring. The rules for the filter chips are in `utils/filters.ts`.

The browser calls only `/api/...`. A proxy removes the `/api` prefix and sends the request
to the API. For example, `/api/readyz` becomes `/readyz`.

- Development: the Nuxt dev server is the proxy (`nitro.devProxy` in `nuxt.config.ts`,
  target `API_URL`).
- Container: nginx is the proxy.

The build holds no API address. No CORS set-up is necessary.

## Run locally with watch

Start the data stores and the API first. From the repository root:

```bash
./run.sh --dev
API/scripts/dev.sh
Frontend/scripts/dev.sh
```

Do not use `./run.sh` without `--dev` at the same time. It starts a frontend container on
the same port.

`Frontend/scripts/dev.sh` does these tasks:

- It reads the config file (`CONFIG_FILE`, default `config/local.env`).
- It installs the dependencies on the first run.
- It proxies `/api` to `http://localhost:$API_PORT`.
- It serves the app on `FRONTEND_PORT` (default 3000) with hot reload.

Node 20.19 or newer, or Node 22.12 or newer, is necessary.

## Run as a container

```bash
Frontend/scripts/start.sh   # builds the image, starts nginx, waits until healthy
Frontend/scripts/stop.sh
```

The [Dockerfile](Dockerfile) builds the static app with `nuxt generate` in a Node 22 image.
It serves the app with `nginx:alpine`.

- nginx sends `/api/` requests to the API. The address is `API_UPSTREAM` (default
  `http://api:8080`). nginx reads it when the container starts, so the image holds no
  address.
- nginx sends unknown paths to `index.html`, so client-side routes work.
- nginx serves the documentation pages under `/docs/`. They are static files. The image builds them in
  its own stage from the markdown files of the repository, so the build context is the repository root
  (`Frontend/compose.yaml`) and the root `.dockerignore` limits what is sent. The **Docs** link in
  `app.vue` is a plain link, not a router link, for this reason. `nuxt dev` does not serve `/docs/`: run
  the site on its own port (see [Documentation site](../site/README.md)).

Open http://localhost:3000 (`FRONTEND_PORT`).

## Our own code is imported explicitly

Nuxt can import `utils/` and `composables/` for you. This project turns that off
(`imports: { scan: false }` in `nuxt.config.ts`). Import our own modules with `~/utils/...`, and
the file shows what it depends on. Vue and Nuxt functions (`ref`, `computed`, `useRoute`) and
components are still automatic.

The plain modules are in `utils/`:

| File | Content |
|---|---|
| `search-params.ts` | the search parameters, and how they map to the page URL and the API query |
| `vehicle.ts` | the vehicle type, its label, and the year rules |
| `format.ts` | how a price or a brand type is shown |
| `filters.ts` | the rules for the filter lists |

## Tests

```bash
npm test    # Vitest: unit tests, no browser
npm run e2e # Playwright: a real browser against the running system
```

The unit tests are in `tests/`, in folders that match the source (`tests/utils/` for `utils/`,
`tests/composables/` for `composables/`, `tests/api/` for `api/`). The composable tests replace the API
client with a fake and check the hard cases: answers that arrive in the wrong order, failures, and the
pause before a type-ahead request. They run in Node with no browser and no Nuxt, so they take about
two seconds. CI runs them.

A composable that uses a Nuxt function (`useRoute`, `useRouter`, `useAsyncData`) gets a stand-in from its test
with `vi.stubGlobal` (see `useSearchUrl.test.ts` and `useSearch.test.ts`).

Build every fake API answer with the typed builders in `tests/helpers/api.ts` (`searchResponse`, `vehicleLists`,
`suggestionList`, `stockOf`, and `failure` with a `Problem`). They take the generated API types, so when the
contract changes the tests stop compiling until the fakes follow. `npm run typecheck` covers the test files.

The end-to-end tests are in `tests/e2e/`. They need the whole system: start it with `./run.sh` in the
repository root, then run `npm run e2e`. They use `E2E_BASE_URL` (default `http://localhost:3000`).
If Playwright's own browser is not installed, set `E2E_CHROMIUM` to a Chrome or Chromium. CI does not run
them, because CI does not start the whole system. `./test-all.sh` in the repository root starts the system, finds
a Chromium on the machine and runs them.

## Lint and type check

```bash
cd Frontend
npm run lint        # ESLint (Nuxt, Vue, TypeScript), then Stylelint (CSS in .css and .vue files)
npm run lint:fix    # apply the automatic fixes
npm run typecheck   # TypeScript check of the pages, components and generated API types
```

Run lint and the type check before you commit frontend changes. CI runs both.

- ESLint uses the configuration from `@nuxt/eslint` (`eslint.config.mjs`). The same file holds the layer
  rules (`no-restricted-imports` and `no-restricted-syntax`). Each rule has a message that says what to use instead.
- Stylelint extends `stylelint-config-standard` and `stylelint-config-recommended-vue`
  (`.stylelintrc.json`).
- The project uses ESLint 9 and Stylelint 17. ESLint 10 and Stylelint 18 need a newer
  Node than 22.12.

On Node 22.12, npm shows an engine warning for `eslint-visitor-keys`, and ESLint shows an
"ExperimentalWarning". These messages do not affect the result.

## Version note

Nuxt 3.21 runs on Node 22.12. Nuxt 4.7 needs Node 22.22.3 or newer. To upgrade Nuxt,
upgrade Node first.
