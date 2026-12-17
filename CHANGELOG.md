# Changelog

Notable changes and decisions, one entry for each, newest last. Add an entry in the same commit as the change.
Each entry starts with a version and its date, in the form `major.minor.patch` (the minor and the patch have two
digits, so `2.09` sorts before `2.10`):

- The **minor** is the number of pull requests merged when the entry was written. The entries made on the branch of
  pull request N+1 have the minor N.
- The **patch** counts the entries since that merge.
- When a pull request is merged, add a line `x.N.00` that links to it. It is the first line of the next version.
- The **major** marks a capability: 1 is the first search (merge of #6), 2 the vehicle lists and type-ahead (#8), 3 the
  relevance and precision work (#16). The next major is the owner's call. The versions mark milestones, not releases.

The working agreements and the table of decisions are in [AGENTS.md](AGENTS.md).

- 0.0.01 (2026-12-11): Repository created; requirements, README skeleton and this file added.
- 0.0.02 (2026-12-11): README updated with the planned architecture, request flow and key decisions.
- 0.0.03 (2026-12-11): Added Frontend, API and DataSources (Postgres, Elasticsearch) directories.
- 0.0.04 (2026-12-11): API scaffolded from Spring Initializr (Boot 4.2.0, Java 21, Maven wrapper,
  package `com.example.partsearch`). `./mvnw verify` passes with JDK 21: the generated
  `contextLoads` test starts real Elasticsearch and Postgres containers (about a minute
  on first run, while images are pulled). Running Docker needs the user in the `docker`
  group; a shell opened before the group was added needs a new login (or `sg docker`).
- Initializr's Testcontainers config pins Elasticsearch 9.3.3 and used `postgres:latest`.
- 0.0.05 (2026-12-11): Postgres added to Docker Compose: root `compose.yaml` includes
  `DataSources/Postgres/compose.yaml` (one compose file per store). Image pinned to
  `postgres:17`, and the API's Testcontainers config now uses the same version.
  `docker compose` needed a credential-free Docker config here because
  `~/.docker/config.json` references a missing `docker-credential-desktop` helper.
- 0.0.06 (2026-12-11): Elasticsearch added to Docker Compose
  (`DataSources/Elasticsearch/compose.yaml`): image `9.3.3` (same as the API tests),
  single node, 512 MB heap, security off and bound to localhost. Verified healthy with a
  green cluster. `vm.max_map_count` on this machine is already 1048576.
- 0.0.07 (2026-12-11): Added `config/local.env`, `config/remote.env.example` and per-store
  `start.sh`/`stop.sh` scripts (replacing `.env.example`). Local mode starts the container;
  remote mode is a no-op. Tested: both stores start healthy, remote mode changes
  nothing, `--volumes` removes the data. Build order from here: root `run.sh`/`stop.sh`,
  API `dev.sh`/`start.sh`/Dockerfile, then the frontend scaffold. A `remote-sim`
  profile (stores locally with security on) is deferred until the remote path works.
- 0.0.08 (2026-12-11): Added root `run.sh` and `stop.sh` (`--config FILE`, `--volumes`). They call
  each store's scripts and skip remote stores. Tested start and stop with `--volumes`.
  The API and frontend will be added to them as their scripts land.
- 0.0.09 (2026-12-11): API reads `POSTGRES_*` and `ELASTICSEARCH_*` env vars (defaults match
  `config/local.env`); Flyway disabled in the API; `open-in-view` off; health shows
  component status. Added `API/dev.sh` (finds JDK 21+, polling recompile loop plus
  DevTools restart). Tested against local stores: health UP for db and Elasticsearch,
  a source edit triggered recompile and restart in under a second. The Flyway starter is
  still a dependency and can be removed when the migrate step exists.
- 0.0.10 (2026-12-11): Added the API Dockerfile (multi-stage, JDK 21 build, JRE 21 run, non-root),
  `API/compose.yaml`, `API/start.sh`/`stop.sh`, and `API_PORT` in the config. Root
  `run.sh` now starts the API after the stores (`--dev` stops after the stores);
  `stop.sh` stops it first. Tested: full `./run.sh` gives a healthy API with db and
  Elasticsearch UP; a mixed config (Postgres "remote" at the Docker host address,
  Elasticsearch local) also works; `./stop.sh --volumes` leaves no containers or volumes.
  The built `enterprise-search-api:local` image (398 MB) is kept as a build cache.
  Set `COMPOSE_IGNORE_ORPHANS` in the scripts since each component runs its own compose
  file in one project.
- 0.0.11 (2026-12-11): Frontend initialized by hand (Nuxt 3.21.11, Vue 3.5, npm, SPA mode) with a
  placeholder page that checks `/api/actuator/health` through the `/api` proxy. Tested
  against the running API container: the page serves and `/api/...` reaches the API with
  the prefix stripped. Lint is not set up yet.
- 0.0.12 (2026-12-11): Added `Frontend/dev.sh` (Node version check, `npm ci` on first run, proxy to
  the API, `FRONTEND_PORT` in the config). Tested against the running API container:
  `/api/...` reached the API and editing `app.vue` triggered an HMR update. The frontend
  container and nginx are the next commit.
- 0.0.13 (2026-12-11): Added the frontend container: multi-stage Dockerfile (Node 22 build with
  `nuxt generate`, `nginx:alpine` run), nginx template that forwards `/api/` to
  `API_UPSTREAM` (read at container start, Docker DNS so startup order does not matter)
  and falls back to `index.html`, `Frontend/compose.yaml`, `start.sh`/`stop.sh`; root
  `run.sh`/`stop.sh` now include it. Fixed `package-lock.json`: the first lock (npm 10.9)
  failed `npm ci` in the `node:22` image; it was regenerated with the image's npm and
  verified with both. Tested the whole stack in containers: page served, `/api` reaches the
  API, unknown routes fall back to the SPA, an unknown API path returns Spring's 404;
  `./stop.sh --volumes` leaves nothing running.
- 0.0.14 (2026-12-11): Boilerplate audit for the first PR. A clean `git clone` runs `./run.sh` to four
  healthy containers, and `API/dev.sh` plus `Frontend/dev.sh` (fresh `npm ci`) work from
  it; everything started was stopped afterwards. Removed the empty Initializr metadata from
  the API pom. Docker group access and the Docker credentials problem are resolved on this
  machine (`~/.docker/config.json` deleted), so `sg docker` and a custom `DOCKER_CONFIG`
  are no longer needed. README setup rewritten; troubleshooting updated.
- 0.0.15 (2026-12-11): Added frontend linting: `@nuxt/eslint` (ESLint 9, `eslint.config.mjs`) and
  Stylelint 17 (`.stylelintrc.json`), `npm run lint` and `lint:fix`. Both pass on the
  existing code and were checked to fail on a deliberately bad file (since deleted).
  `npm ci` works in the `node:22` image and with the local npm 10.9, and the frontend
  image still builds. Known noise on Node 22.12: an engine warning for
  `eslint-visitor-keys` and an ESLint ExperimentalWarning.
- 0.0.16 (2026-12-11): Added the next-steps list above, including the TypeScript type-check setup and
  API-generated types, deferred until after the boilerplate PR.
- 0.0.17 (2026-12-11): Audit of config, READMEs and ignore files: config keys, doc links and script
  names all resolve, no generated or secret files are tracked. Added editor and OS entries
  to the root `.gitignore` and noted in the API README that Flyway is switched off.
- 0.0.18 (2026-12-11): Simplified the root README setup to the default run plus a table pointing to
  each project's README. Configuration and remote-store details moved to `config/README.md`.
- 0.0.19 (2026-12-11): Root README rewritten for interviewers: short, simplified technical English,
  with the exercise's headings (setup, architecture, sample queries, key decisions). The
  Docker credentials note moved to `DataSources/README.md`. Added a writing-style rule.
- 0.0.20 (2026-12-11): Aligned the project READMEs with the plain-language style (short, active
  sentences, bullets for lists) and wrote "frontend" as one word everywhere except
  `Requirements.md`. Fixed `Frontend/README.md`: it said `./run.sh` could run before
  `Frontend/dev.sh`, but that starts a frontend container on the same port.
- 0.1.00 (2026-12-11): Merged [PR #1](https://github.com/xanderyzwich/Enterprise-Search/pull/1) (branch `feature/search-poc`).
- 0.1.01 (2026-12-11): Added liveness and readiness probes (`/livez`, `/readyz`), a separate
  management port (`API_MANAGEMENT_PORT`, default 8081) for health details, info, metrics
  and Prometheus, and build info. Compose healthcheck and the frontend placeholder now use
  `/readyz`. Tests cover the probes, the port split and the endpoints that must stay off.
  Planned for the search work: a health check for the search alias and custom metrics
  (search latency, zero-result count, hydration time). Git commit in `/info` is not
  possible in the image build, which has no `.git`.
- 0.1.02 (2026-12-11): Added the reach goal of frontend actuator pages (`/api-health/*`) to the next steps.
- 0.1.03 (2026-12-11): Recorded the observability plan for the search work, the login design for the
  actuator pages, and what is out of scope.
- 0.1.04 (2026-12-11): Added GitHub Actions workflows for pull requests: frontend lint and API tests,
  each limited to changes in its own project (no stack smoke test, to keep CI light). Not yet run on GitHub: the first run happens after the branch is pushed.
- 0.2.00 (2026-12-11): Merged [PR #2](https://github.com/xanderyzwich/Enterprise-Search/pull/2) (branch `feature/actuator-observability`).
- 0.2.01 (2026-12-11): Added the fixed vehicle set (`vehicle_generations.csv`) and category tree
  (`categories.csv`) in `API/src/main/resources/seed/`, with a README that describes the
  planned spec-driven generator. Closed three open questions (where the files live, which
  vehicles, what the tree contains).
- 0.2.02 (2026-12-11): Wrote `docs/data-rules.md` (brands, SKUs, fitment, cross-references, generation).
  Decided: one invented `<Make> OEM` brand for each make, no sister makes, fitment as scopes
  that cover one generation, one model across generations, or a group of models. The rules
  are independent of the generator, and a validation test checks them.
- 0.2.03 (2026-12-11): Added the schema (`V1__create_schema.sql`: brand, brand_make, category, vehicle, sku,
  fitment, part_number_xref), the migrate step (`DataSources/Postgres/migrate.sh`, Flyway
  container, own credentials `POSTGRES_MIGRATE_*`) and `SchemaMigrationTests`. Removed the Flyway
  starter from the API. `run.sh` migrates a local database and never a remote one. Corrected
  rule X3: an OEM number identifies one SKU, interchange numbers can repeat.
- 0.2.04 (2026-12-11): Scoped the store experience: one store and one warehouse, on-hand stock in search
  results, warehouse stock in a modal on demand. Dropped interchange numbers and the
  `part_number_xref` table (rules X1 to X3) and the alternatives feature. Replaced them with an
  `inventory` table (one row for each SKU) and inventory rules I1 to I4. Amended the schema commit.
- 0.2.05 (2026-12-11): Changed generation to application-first. Brought interchange back as one column,
  `sku.interchange_group_id`, not a table: a group is one OEM SKU and its aftermarket alternatives.
  Added rules IG1 to IG7 and changed S3 to a group-level price rule. Alternatives of a SKU are the
  other SKUs in its group. Amended the schema commit.
- 0.2.06 (2026-12-11): Built the seed generator (`API/seed.sh`, `SeedGenerator`) and part specs
  (`part_specs.csv`, `part_archetypes.csv`, `brands.csv`). Generating 50,000 SKUs takes about 3
  seconds, and a 500-SKU set was too sparse for vehicle search (a 2015 Civic matched no filters), so
  the committed data is the full 50,000 SKUs, 440,000 fitment rows, as gzipped CSV (2.6 MB). Added
  `load.sh` and the `seed` compose service; `run.sh` loads an empty local database. Cut
  `fitment_groups.csv` from the first version. The validation test (`SeedRules`) checks the
  cross-row rules on generated and committed data. Fitted SKUs average about 10 vehicles, so
  rule F8 now says 5 to 40.
- 0.2.07 (2026-12-11): Added `DataSources/Postgres/setup.sh` (start, migrate, load) with a spinner, elapsed time and
  a progress bar for the load, and `DataSources/progress.sh`. `run.sh` calls it. `load.sql` now prints
  one `LOAD <table>` line for each table. Flyway connection retries are down to 1 (a wrong password
  failed after 33 seconds, now a few). Follow-up: the other start scripts could use the same helpers.
- 0.2.08 (2026-12-11): A failed setup step now ends with a message that names the step, and `run.sh` says that it
  stopped before starting anything else. Before, the last thing on screen was the raw error output.
- 0.3.00 (2026-12-11): Merged [PR #3](https://github.com/xanderyzwich/Enterprise-Search/pull/3) (branch `feature/data-schema`).
- 0.3.01 (2026-12-11): Built the search index. API packages are `postgres`, `elasticsearch`, `service`
  (controller comes with search). 50,000 SKUs give 488,174 Lucene documents (438,174 are nested
  fitment) in 28 MB, built in 9 seconds. Checked by hand on the real data: "brake shoe" finds
  brake pads, a 2015 Honda Civic brake-pad filter returns 25 parts, part-number prefix and
  type-ahead work, `/readyz` is UP. Open points: the `--reindex` flag and an admin endpoint were
  not built (startup mode only); the generator is still in `src/main`; synonyms were not
  checked against every category name.
- 0.4.00 (2026-12-11): Merged [PR #4](https://github.com/xanderyzwich/Enterprise-Search/pull/4) (branch `feature/search-index`).
- 0.4.01 (2026-12-11): Built the search API: `GET /search` (text, vehicle, filters, facets, sort, paging, debug) and
  `GET /sku/warehouse-check/{code}`. Packages: `controller` (new), `service`, `postgres`, `elasticsearch`.
  Tests were requested with the API work: 86 in total. New ones use a shared `TestCatalog` fixture on
  real Postgres and Elasticsearch (searcher, service with live price and stale hits, HTTP contract and
  errors) plus unit tests for `SearchCriteria` and `IndexDefinition`. Checked by hand on the 50,000
  SKUs through the frontend proxy: 33 to 63 ms for a vehicle search. Found by tests: 75% of two words
  rounds down to one word, so short queries matched too much; now `2<75%`. Open points: ranking is not
  tuned (a vehicle search lists cheap aftermarket parts before OEM parts at equal score), no relevance
  evaluation yet, index health and info contributor not built, `/search` has no rate limit, and
  `debug=true` is open to every caller.
- 0.4.02 (2026-12-11): Before the API PR: highlights now use the Elasticsearch html encoder (part text cannot inject
  tags; the frontend may render the highlight fields as HTML), and `q` is limited to 200 characters and each
  filter to 20 values. 88 tests.
- 0.4.03 (2026-12-11): Added Lombok (see the Boilerplate decision). 189 lines removed, mostly entity getters and
  constructors. Metric descriptions in `SearchService` were dropped, because the meters are now looked up by name.

- 0.4.04 (2026-12-11): 503 handling for index and catalog outages (see the Outages decision). 98 tests. Not covered by a real
  test: a Postgres outage (only the handler is unit-tested); the Elasticsearch outage was checked by hand.
- 0.5.00 (2026-12-11): Merged [PR #5](https://github.com/xanderyzwich/Enterprise-Search/pull/5) (branch `feature/search-api`).
- 0.5.01 (2026-12-11): Built the frontend start: search form, results page, filters, warehouse dialog (see the Frontend UI
  decision). Added `universal` to the search items so a card can say "Universal fit". Checked in a real headless
  Chromium (Playwright, driven from a scratch script, not committed) against the full stack: 15 steps pass, including
  the year box, URL state, reload and back, filters, sort, the dialog, empty and 503 states and a 390 px screen.
  Found and fixed on the way: nginx redirected `/search` to `/search/` and dropped the port (a refresh or shared link
  would have failed); now the SPA shell is served for any non-file path, and a missing file under `/_nuxt/` is a 404.
  Open: no automated frontend tests (utils/search.ts is pure and easy to test); CI does not build the frontend;
  home shortcuts are the 12 largest categories, which looks arbitrary; type and fit tags rely on the API's `universal`.
- 1.6.00 (2026-12-11): Merged [PR #6](https://github.com/xanderyzwich/Enterprise-Search/pull/6) (branch `feature/search-ui`).
- 1.6.01 (2026-12-11): Added the OpenAPI flow (see the OpenAPI decision): springdoc, `openapi.json`, spec test, generator
  scripts, `.githooks/pre-commit`, CI drift checks, and generated frontend types replacing the hand-written ones.
  Found on the way: springdoc drops the default 200 response when any `@ApiResponse` is present (declare it);
  class-level `requiredMode` does not reach record fields (use the customizer); the generated types cover
  query parameters loosely. The pages type-check against the generated types (checked with `vue-tsc` from a temporary
  install; `vue-tsc` is not a project dependency yet). Open: a `typecheck` script in the frontend, a typed client.
- 1.6.02 (2026-12-11): Added `npm run typecheck` (`nuxt typecheck`, with `typescript`, `vue-tsc` and `@types/node` as dev
  dependencies) and a CI step. It passes. Two fixes were needed in `nuxt.config.ts`: Node types for `process`, and a
  loose cast on `nitro` because the Nuxt config type does not list the documented `devProxy` option.
- 1.7.00 (2026-12-11): Merged [PR #7](https://github.com/xanderyzwich/Enterprise-Search/pull/7) (branch `feature/openapi-types`).
- 1.7.01 (2026-12-11): Built the vehicle dropdowns and the type-ahead. API: `GET /vehicle/options` (Postgres, distinct values,
  each list narrowed by the other fields) and `GET /search/suggestions` (Elasticsearch, the existing `name.prefix`
  and `sku_code` fields, so no reindex). Decisions made without asking: plural paths `/vehicle/options` and
  `/search/suggestions` (they return many items); the year stays a typed box and narrows the lists; at most 3
  categories, 2 brands and 5 parts; text under 2 characters gives an empty list. First version suggested brands
  and categories of any part that matched, which was noise ("catal" offered brands that sell converters), so a
  brand or category must now match the typed words itself, and part names are shown once. The spec test now loads
  every controller, so a new endpoint cannot be left out of `openapi.json`. Browser checks found and fixed:
  reka-ui 2.12 binds the input text to the input's own `v-model` (the root has no `searchTerm`); Chrome clears a
  `type=search` input on Escape (use `type=text`); the list highlights its first line, so Enter would pick it
  (Enter now searches the typed text unless an arrow key was used). Open: suggestions are not personalized or
  ranked by popularity; no frontend unit tests for the keyboard rules; a vehicle chosen on an old URL that is not in
  the lists is cleared from the form (the results still use the URL).
- 1.7.02 (2026-12-11): Reworked after review. The vehicle lists are top-down (the make list is never narrowed by a
  model; model and engine are disabled until their parent is chosen; changing a choice clears the ones below and
  empties their lists at once, so an old make's models cannot be picked while the new ones load). Enter now uses
  the default behavior of the list (picks the highlighted line); Escape then Enter searches the typed text. The
  type-ahead pause is 100 ms. The form is split into `SearchTextField` and `VehicleFields`, each making its own
  requests, held together by `SearchForm`. A nested make/model/engine tree was considered (real data: 814 vehicle
  rows, 8 makes, 32 models, 97 make/model/engine combinations, so it would be small) and rejected by the user in favor
  of one request for each choice, which also scales to a large catalog. Open: with a year typed, a make that has no
  car in that year disappears from the make list, which can surprise a shopper.
- 2.8.00 (2026-12-11): Merged [PR #8](https://github.com/xanderyzwich/Enterprise-Search/pull/8) (branch `feature/vehicle-search-inputs`).
- 2.8.01 (2026-12-14): Moved the response records (`SearchResponse`, `WarehouseCheckResponse`, `VehicleOptionsResponse`,
  `SuggestionsResponse`, `ProblemResponse`) from `controller` into `controller.dto`, at the user's request. A pure
  move: `openapi.json` and the frontend types did not change, 125 tests pass. There are no request records:
  every input is a `@RequestParam`. A new endpoint's response record goes in `controller.dto`. The records are
  public (the controllers are package-private), and the javadoc links to `OpenApiConfig` and `ApiExceptionHandler`
  became `{@code}` because those classes stay package-private in `controller`.
- 2.8.02 (2026-12-14): `ApiExceptionHandler` moved to `controller.advice` and `OpenApiConfig` to `config`, because they
  apply to every endpoint and are not endpoints. The user accepts a one-class package when it names a role. Both
  classes became public so `OpenApiSpecTests` (in `controller`) can `@Import` them; Java has no parent/child access
  between packages. The handler's test moved with it. Their members stay package-private. The spec is unchanged.
- 2.8.03 (2026-12-14): `elasticsearch` split by job and by kind, at the user's direction: `index` (`PartIndex`,
  `IndexDefinition`) and `search` (`PartSearcher`, `PartSuggester`), each with its own `entity` or `dto` below it, and
  `exception` for `IndexUnavailableException`. `PartDocument` is in `index.entity`, not directly in `index`, because a
  second index would bring its own documents. Naming rule used in every layer: `entity` is something stored, `dto` is
  data passed in or out (so the search query and result records are `dto`, not `entity`). `search` depends on `index`
  (the alias name), never the reverse. Tests moved to the package of the class they test.
- 2.8.04 (2026-12-14): The five JPA entities moved to `postgres.entity`; the repositories stay in `postgres`. Same rule as
  `elasticsearch`: `entity` is something stored. Entity scanning needs no setting, because Spring Boot scans from the
  application package down.
- 2.8.05 (2026-12-14): The three repositories moved to `postgres.repository`, so `postgres` holds two packages and no
  loose classes, like `elasticsearch`. Done at the user's request after the entities moved. Spring Data finds the
  repositories without any setting, because it scans from the application package down.
- 2.8.06 (2026-12-14): The `service` package got the same treatment: records (`Part`, `SearchCriteria`, `SearchPage`,
  `Suggestion`, `VehicleOptions`, `WarehouseStock`, `IndexResult`) in `service.dto` and the two exceptions in
  `service.exception`. `dto` is right for these because the rule is "data passed in or out of the layer". The rule
  is now written in the new "Code structure" section. `IndexStartupRunner` stays with the services.
- 2.8.07 (2026-12-14): The API's shell scripts (`dev.sh`, `start.sh`, `stop.sh`, `seed.sh`, `jdk.sh`) moved into
  `API/scripts/`, next to `generate-openapi.sh`, at the user's request. Paths inside them now go up one more level
  (`../../config/local.env`), the root `run.sh` and `stop.sh` call the new paths, and the pre-commit hook now watches
  only `generate-openapi.sh` and `jdk.sh` in that folder (any other script change no longer starts it). `Frontend/`
  and `DataSources/` keep their scripts at the top of their folders for now. The Dockerfile and compose file stay
  in `API/`.
- 2.8.08 (2026-12-14): The "Code structure" rules moved from this file to `API/docs/code-structure.md` (they are Java rules, so
  they live with the API; the frontend gets its own file if it needs one); this file now only points to it. Also removed five unused imports that the service move had added by mistake (the word `Part` or
  `Suggestion` matched a nested record of the same name). They never broke the build, because the nested type hides
  the import, and no store class imports `service`. Lesson for the next big move: check for unused imports after a
  scripted move.
- 2.8.09 (2026-12-14): Added `.editorconfig` at the root (UTF-8, LF, final newline, no trailing spaces, 2-space indent;
  Markdown keeps trailing spaces; `.cmd` keeps CRLF) and `API/.editorconfig` (tabs for Java and `pom.xml`, which is what
  the code already uses; `mvnw` untouched). It records the existing style and changes no code, apart from one missing
  final newline in `Frontend/assets/css/tailwind.css`. Import order is NOT in it: the files are not consistent
  (tests put static imports first, some blocks mix project and third-party imports), so an IDE layout rule
  would reshuffle files. No formatter or linter was added for Java, because there is no drift to fix.
- 2.8.10 (2026-12-14): Import order defined at the user's request (project imports above the libraries) in
  `API/.editorconfig` for IntelliJ and in `API/docs/code-structure.md`: `com.example`, then `java`/`javax`, then the
  libraries, then static imports; each block sorted by name; no star imports. Applied to 34 Java files by script (a
  pure reorder, no code change). This replaces the earlier note that import order was left out. Google Java Style was
  considered as a base and not adopted (see the answer in the session: it uses 2-space indent, one sorted import block
  and a 100-column limit, which would reformat every file and conflict with the tabs and the project-first order).
- 2.9.00 (2026-12-14): Merged [PR #9](https://github.com/xanderyzwich/Enterprise-Search/pull/9) (branch `feature/api-package-structure`).
- 2.9.01 (2026-12-14): Frontend restructure branch (`feature/frontend-structure`), step 1 and 2. Added Vitest (`npm test`, in CI)
  with 24 tests for the URL and formatting code, which closes the "no automated frontend tests" item above. Split
  `utils/search.ts` into `search-params.ts`, `vehicle.ts`, `format.ts` and `filters.ts` (`SearchParams` now extends
  `Vehicle`, so there is no circular import). Own code is imported explicitly (`imports.scan: false`); Vue and Nuxt
  functions and components stay automatic. Checked that the setting works: a missing import is now a type error.
  Internal imports (`~/`) come before libraries in the frontend, like the project-first order in Java.
- 2.9.02 (2026-12-14): Frontend restructure, step 3. Rule: components do not call the network; composables do; one typed
  client (`api/client.ts`, `openapi-fetch` on the generated types) knows the URLs. `apiQueryFromParams` is typed with
  the generated `/search` query type. The vehicle-fitting rule moved from the component into a pure util
  (`fitVehicleToOptions`) with tests. `useSearch` returns `failure` (status and problem), because Nuxt wraps an error
  thrown in a data fetch and keeps ours only as `cause`; the end-to-end test of a failed search caught this.
  Composable tests mock the client and check late answers, failures and the typing pause (mutation-checked: removing
  the latest-answer guard makes them fail). Added Playwright end-to-end tests (`npm run e2e`, not in CI). They ran
  24/24 on the old build first, then on the refactored code, so they show the behavior did not change.
- 2.9.03 (2026-12-14): Frontend restructure, step 4. `useSearchUrl()` owns the URL state (`params`, `update`, `newSearch`),
  and `chipsFor(params)` in `utils/filters.ts` builds the filter chips as `{label, patch}`, with tests. The pages keep
  layout and wiring only. Added end-to-end tests for the chips, the page reset and the category shortcuts, and ran
  them on the old build too (27/27 on both).
- 2.9.04 (2026-12-14): Frontend restructure, step 5. Components are grouped by feature (`components/search/`,
  `components/results/`, `ui/`), with `pathPrefix: false` so names stay `<VehicleFields>`; `ui/` is left to the shadcn
  module. Fixed the mis-indented template of `SearchTextField`. Checked: Nuxt registers each name once, build and 27
  end-to-end tests pass. The dev log shows `Failed to resolve import "#app-manifest"` eight times; `main` shows it
  too, so it is a Nuxt dev message, not ours.
- 2.9.05 (2026-12-14): Frontend restructure, step 6. Moved `dev.sh`, `start.sh` and `stop.sh` into `Frontend/scripts/`, like
  `API/scripts/` (paths, `run.sh`, `stop.sh` and the READMEs updated). Decision: the Dockerfile, `compose.yaml` and
  `nginx.conf.template` stay in `Frontend/`, like the API's, so both projects look the same (my first plan moved them
  to `docker/`). Checked: the scripts pass a syntax check, `stop.sh` and `start.sh` rebuilt a healthy container,
  all 27 end-to-end tests pass against it, and `dev.sh` starts the dev server and proxies `/api`.
- 2.9.06 (2026-12-14): Frontend restructure, step 7. Replaced the two `v-html` uses in `PartCard` with `HighlightedText` and
  `utils/highlight.ts` (13 unit tests), and removed the lint suppressions. Reason: the API sends the raw part name,
  not escaped, when Elasticsearch gives no name highlight (`SearchService`), so `v-html` could run HTML from a part
  name. An end-to-end test with a hostile name fails on the old build and passes now (28/28). Open for the API:
  escape that fallback, or send the name and its marks separately.
- 2.9.07 (2026-12-14): Frontend restructure, step 8. Added `Frontend/docs/code-structure.md` (layers, explicit imports,
  composables, components, tests, style) and ESLint layer rules in `eslint.config.mjs`: no network calls and no
  `~/api` imports in pages and components; `api/` below composables; composables not importing components; `utils/`
  without Vue or Nuxt (type imports allowed). Checked by planting a violation for every rule, which failed the lint
  with its message; the real code lints clean. A first run showed no errors only because the config was invalid
  (`group` must be an array) and my filter hid the crash: check exit codes, not only filtered output. Not enforced
  by lint, review only: import order (`~/` before libraries), since no import-order plugin is installed.
- 2.10.00 (2026-12-14): Merged [PR #10](https://github.com/xanderyzwich/Enterprise-Search/pull/10) (branch `feature/frontend-structure`).
- 2.10.01 (2026-12-14): API fix found during the frontend restructure. `SearchService` sent the raw part name as
  `highlightedName` when Elasticsearch gave no name highlight (a filter-only search), while a highlighted name is
  HTML escaped. The fallback is now escaped with `HtmlUtils.htmlEscape`, so `highlightedName` is always safe to show.
  A test with a name that holds HTML failed before the fix. The OpenAPI description of the field changed, so
  `API/openapi.json` and `Frontend/types/api.generated.ts` changed by one comment line. The frontend no longer
  trusts this either way (`HighlightedText`).
- 2.11.00 (2026-12-14): Merged [PR #11](https://github.com/xanderyzwich/Enterprise-Search/pull/11) (branch `fix/escape-name-highlight-fallback`).
- 2.11.01 (2026-12-14): Type-ahead now reads the alias rules (branch `feature/search-aliases`, first commit). Cause: typing
  "windshield" completed nothing, because the suggester used plain prefix fields and the synonym file only worked at search
  time, and the category check required the typed words to start the category's own name. New class `SynonymRules` is the
  one reader of `search/synonyms.txt`: the index gets the rules from it, and `alternatives(typed)` tells the suggester what
  else the typed text may mean (a term, the start of a term, or a term plus more words). Alias hits rank below direct hits
  (boost 0.5). `PartSuggestions` has a new `texts` field. The service offers a category when the typed words start its
  name, or, for an alias, when its name is inside the alias; plural endings are ignored in that comparison. A typed
  plural also tries the singular, because the prefix fields do not stem. Tests: `SynonymRulesTests` and
  `SuggestionServiceTests` need no containers; the endpoint tests cover `windshield`, an alias with an unfinished word, and a plural.
- 2.11.02 (2026-12-14): Alias list expanded (branch `feature/search-aliases`, second commit). `search/synonyms.txt` now has about
  150 lines in groups (brakes, engine, filters, electrical, batteries, lighting, cooling, suspension, exhaust, fluids,
  wipers, accessories): old names (`generator`, `cam belt`, `sealed beam`, `fan belt`), counter slang (`blinker`, `jump box`),
  UK spellings (`windscreen`, `silencer`, `tyre`), trade names and short forms (`atf`, `o2 sensor`, `ps fluid`). Method: wrote 157
  aliases with the category each should reach, ran them against the running stack on the 50,000 parts, before and after:
  144 of 159 had a problem in search or type-ahead before, 0 of 157 after. Decisions: (1) most lines are one way, since an
  equal line made "wiper" mean "wiper blade" and "windshield wiper motor" returned blades, and "battery" mean "car battery";
  I removed those two groups. (2) `brake shoe` used to be equal to `brake pad`, so a search for pads showed shoes. It is
  now one way (shoe also shows pads, for an old timer; pads do not show shoes). (3) `brake pad, brake pads` stays as an
  equal line on purpose: it keeps the words together as one clause, so "ceramic brake pads" still needs both clauses
  (a test showed that removing the line returned all pads). (4) I did not add "tranny" (slang for a transmission, and
  an offensive word in another sense): `trans`, `atf` and `trans fluid` cover it. (5) Misspellings are not covered.
  Found and left for the relevance work: "synthetic oil" ranks Oil Filters first, because the filter names hold both words.
  Tests: `SynonymFileTests` (the file follows its own rules) and alias cases in `PartSearcherTests` and the endpoint tests.
- 2.11.03 (2026-12-14): Browser tests after the alias change (branch `feature/search-aliases`). The test "a brand filter narrows the
  results" failed because "brake pads" now returns only pads (806; it used to mix in shoes), so the first filter checkbox,
  the "Brake Pads" category, no longer narrows anything. The test now picks a brand on purpose. Added a browser test for
  "windshield" (an old name completes to Wiper Blades). All 29 browser tests pass against the rebuilt containers.
- 2.12.00 (2026-12-14): Merged [PR #12](https://github.com/xanderyzwich/Enterprise-Search/pull/12) (branch `feature/search-aliases`).
- 2.12.01 (2026-12-14): Golden queries (branch `feature/search-relevance`). `GoldenQueryTests` loads the committed 50,000-part seed
  into the test containers (`SeedCatalog`, COPY in the order of `load.sql`) and runs 207 lines of
  `golden-queries.tsv`: part types, extra words, part numbers, brand, vehicle and the 157 aliases. A line marked as
  known must fail, so a fix cannot go unnoticed. Seven known failures: the synthetic oil group (3), one extra word that
  no part has ("spark plug set", "engine oil filter"), and department names that are not searched ("suspension",
  "lighting"). Run needs JDK 21 (`~/.jdks/...`); the default `java` here is 8.
- 2.12.02 (2026-12-14): Relevance fix 1, phrase bonus (branch `feature/search-relevance`). `PartSearcher.textQuery` adds two
  should clauses: `match_phrase` on `category.text` (boost 8) and on `name` (boost 3). The category bonus is larger
  because "Synthetic Oil Filter" holds the phrase "synthetic oil" in its name too. "synthetic oil", "synthetic motor
  oil" and "full synthetic" now rank the Synthetic Oil category first (before, Oil Filters). "synthetic oil filter"
  still gives filters. The 3 known marks are removed. 361 API tests pass (154 + 207 golden). The boosts are tuned
  on these queries only: change them with the golden queries running.
- 2.12.03 (2026-12-14): Relevance fix 2, departments (branch `feature/search-relevance`). `category_group` got a `text` sub-field
  (`part_text` analyzers) and `category_group.text` (weight 1) joins the `multi_match`. "suspension" gave 0 results and
  gives 6,465 now; "lighting" 4,201; "electrical" 3,934. Cost to know: "engine" went from 924 to 6,368 results and
  "battery" from 1,379 to 1,565 (the whole department); the top results are unchanged. Needs a reindex (mapping change).
  Two known marks removed; 3 lines added. All API tests pass.
- 2.12.04 (2026-12-14): Relevance fix 3, retry when nothing is found (branch `feature/search-relevance`). `PartSearcher.search`
  runs the query a second time with `minimum_should_match: "-1"` when the first finds 0 results and the text has two
  or more words. "spark plug set" and "tail light bulb" find their parts now. Decisions to review: (1) the response
  does not say that the search was relaxed (the debug JSON shows the second request); (2) "brake pds" (a typo) used
  to find nothing and now returns the brake parts; real misspelling handling needs fuzzy matching (BACKLOG.md);
  (3) "engine oil filter" is still a known failure: the alias "engine oil" counts as one word, so Motor Oil wins.
  All API tests pass.
- 2.12.05 (2026-12-14): UI limits of the API (branch `feature/search-relevance`). Checked what the UI does with the three 400 cases
  of the API. Two were real: (1) the search box had no limit, so 201 characters gave an error; it has `maxlength` 200
  now (`MAX_TEXT_LENGTH`); (2) the pager counted all pages (35,600 results = 1,780 pages) and the API returns only
  the first 10,000 results, so page 501 and more gave an error. `pageCount()` stops at 500 pages and the results page
  says "Only the first 10,000 results can be shown". The third case, more than 20 filter values, is not guarded: a person
  would have to tick 21 boxes of one list (the lists hold up to 50 values). Not checked in the UI, a backlog item. Not covered: a URL typed by hand with
  `page=900` or a long `q` still shows the error alert (it is the right answer to a wrong URL). Unit test for
  `pageCount`, 2 browser tests; 31 of 31 browser tests pass on the rebuilt stack.
- 2.13.00 (2026-12-14): Merged [PR #13](https://github.com/xanderyzwich/Enterprise-Search/pull/13) (branch `feature/search-relevance`).
- 2.13.01 (2026-12-14): Category specificity (branch `feature/category-specificity`). New `CategoryMatcher` (service layer):
  a category matches when every word of its name is in the text (after plural cut and alias expansion); weight is
  4 per word, plus 4 when the category's last word is the last word of the text (the head noun: an oil filter is a
  filter). `SearchService` puts the top 3 matches in `PartSearchQuery.categoryBoosts`; `PartSearcher` adds a `term`
  should clause on `category` with that boost. A boost, never a filter. "engine oil filter" is fixed (it was the
  known failure), and "synthetic oil filter" gives Oil Filters on purpose. Decisions to review: (1) new
  `SynonymRules.expansions()` is `alternatives()` without the "start of a term" guess, because "brake" must not
  become "brake pad" here; (2) the matcher reads the 93 category names once and again after each index rebuild
  (`IndexService` calls `refresh()`). A 10-minute cache was my first version: in the full suite another test class
  filled it with its small catalog and the golden test failed. (3) The weights (4 and 4) were not tuned: all 215
  golden lines passed at the first values. 381 API tests pass.
- 2.14.00 (2026-12-14): Merged [PR #14](https://github.com/xanderyzwich/Enterprise-Search/pull/14) (branch `feature/category-specificity`).
- 2.14.01 (2026-12-14): CI, Maven download retry (branch `ci/retry-maven-download`). Two runs of the API and API contract
  checks failed once and passed on a re-run. The one log I could read says `wget: Failed to fetch
  .../apache-maven-3.10.3-bin.zip`: the Maven wrapper downloads Maven itself and does not retry. Both workflows
  (`api.yml`, `api-contract.yml`) have a step "Download Maven" that runs `./mvnw --version` up to 3 times (pauses of
  10 and 20 s), and an `actions/cache` for `~/.m2/wrapper` (`setup-java` with `cache: maven` caches only
  `~/.m2/repository`). Decision to review: the build and the tests are not retried, so a flaky or failing test
  still shows. Maven's own dependency downloads retry 3 times by default and are unchanged. Tested here with the
  loop only (flaky, always failing and the real wrapper); the workflows themselves can run only on GitHub.
- 2.15.00 (2026-12-14): Merged [PR #15](https://github.com/xanderyzwich/Enterprise-Search/pull/15) (branch `ci/retry-maven-download`).
- 2.15.01 (2026-12-14): Precision golden lines (branch `feature/relevance-precision`). `GoldenQueryTests` has a new expectation,
  `names: a;b` (at least 90% of the top names hold every word), and expectations can be joined with `|`. 20 lines check
  that the typed attribute is in the names (material, position, size, type, brand): all pass, 24 of 24 in the top
  results. 48 lines check names of two or three words in all 12 groups: 46 pass. Two known failures: "oil pan
  gasket" (0 results: two words are in no part and the retry lets only one miss) and "brake pad hardware" (the 806
  brake pads: Brake Pads names all its words, the hardware kit lacks "kit"). 283 golden lines in all.
- 2.15.02 (2026-12-14): Precision fix 1, the product word (branch `feature/relevance-precision`). `CategoryMatcher` also matches a
  category that holds the last word of the text and more than half of its own words (at least two matched):
  weight is 4 per matched word plus the head bonus 4. "brake pad hardware" now gives Brake Hardware Kits (it
  lacked "kit") and not the 806 pads, whose full name matched but is only a modifier of the product "hardware".
  Side effect to know: "brake pad kit" gives the hardware kits too. Two unit tests; one known mark removed.
  451 API tests pass.
- 2.15.03 (2026-12-14): Precision fix 2, the product alone (branch `feature/relevance-precision`). `PartSearcher.search` has a
  third step: with three words or more, and nothing found even with one word allowed to miss, it searches the
  last word alone (`PartSearchQuery.withText`; the category boosts are dropped, they belong to the old text).
  "oil pan gasket" and "valve cover gasket" give Gaskets and Seals (before, 0 results). Side effect to know: unknown
  words before a product are ignored, so "xxyy zzqq blade" shows blades. The response does not say so (same
  backlog item as the first retry). One unit test and one golden line added; both known marks removed.
  453 API tests pass.
- 3.16.00 (2026-12-14): Merged [PR #16](https://github.com/xanderyzwich/Enterprise-Search/pull/16) (branch `feature/relevance-precision`).
- 3.16.01 (2026-12-14): README (branch `docs/readme-examples-decisions`). The root README was out of date: "Sample queries" said "Not
  written yet", "Relevance before features" said "planned", and "do not use mocks" was overstated. Now: a table of
  sample queries (each one run through the frontend proxy on the rebuilt stack: same top categories as written),
  "How relevance is checked" (the golden queries and their command), and "Key technical decisions" in four groups
  (Search, Architecture, Quality, Left out on purpose) with the cost of each. The hybrid and vector search bullet
  is the text the user approved, plus the user's reason: an unpaid proof of concept with limited time and money (the
  free route is about a week of work; Elasticsearch's built-in models and RRF retriever need a paid license or a
  trial, per Elastic's docs and forum, to be re-checked before relying on it). "Known limits" in the README repeats three open items of `BACKLOG.md`, and
  the README links to it. Also fixed here: the Frontend UI row said highlights use
  `v-html` (PR #10 replaced it).
- 3.16.02 (2026-12-14): BACKLOG.md is in the repository now (branch `docs/readme-examples-decisions`). It was a local file; it is rewritten for
  readers: finished items moved to "Done" with their PR numbers, the answered README plan removed, the 400-errors item
  narrowed to "more than 20 filter values", and an interview item and a hybrid-search idea added.
- 3.17.00 (2026-12-14): Merged [PR #17](https://github.com/xanderyzwich/Enterprise-Search/pull/17) (branch `docs/readme-examples-decisions`).
- 3.17.01 (2026-12-14): A relaxed search is marked (branch `feature/relaxed-search-notice`). `PartSearchResult`, `SearchPage` and
  `SearchResponse` get an optional `relaxation` (`kind` ONE_WORD_MAY_MISS or PRODUCT_WORD_ONLY, and `searchedText`).
  It is set in the retry ladder of `PartSearcher.search`, and left out when the search ran as typed or when even
  the retries found nothing (nothing to explain). The page shows a quiet line (`RelaxedNotice`, wording in
  `utils/relaxation.ts`), as text and with `role="status"`. Golden queries: a new `relaxed:` expectation, and a line
  without it must run as typed, so a change that relaxes more searches fails a test. Only 2 of the 283 lines
  needed the mark ("oil pan gasket", "valve cover gasket"); "brake pds" and "xxyy zzqq blade" were added. Found on
  the way: "spark plug set" never needed the retry (3 words need 75% to match), so the README row and a code
  comment that used it as the example were wrong; both are fixed. 460 API tests, 80 frontend unit tests and 33
  browser tests pass.
- 3.18.00 (2026-12-14): Merged [PR #18](https://github.com/xanderyzwich/Enterprise-Search/pull/18) (branch `feature/relaxed-search-notice`).
- 3.18.01 (2026-12-14): Test refinement, tier one (branch `test/tier-one-refinement`). (1) The filter cap is 50, not 20: the facets
  list up to 50 values (`PartSearcher.FACET_SIZE`), so with a cap of 20 a shopper could tick a 21st box and get a 400.
  A test ties the two numbers. This replaces the unguarded case that the 2026-12-15 entry left open. (2) The frontend
  test fakes are built by typed builders in `tests/helpers/api.ts`, from the generated types. Checked by breaking a
  builder on purpose: `npm run typecheck` failed with TS2353. (3) New unit tests for `useSearch` and `useSearchUrl`
  (the Nuxt functions are stubbed with `vi.stubGlobal`). Checked by mutation: removing the page reset and the abort
  signal each fails a test. (4) `./test-all.sh` runs the frontend checks, the API tests and the browser tests (it starts
  and stops the system, and finds a Chromium on the machine without downloading one). One run passed: 88 unit tests,
  461 API tests, 33 browser tests.
- 3.19.00 (2026-12-14): Merged [PR #19](https://github.com/xanderyzwich/Enterprise-Search/pull/19) (branch `test/tier-one-refinement`).
- 3.19.01 (2026-12-15): Documentation of the structure (branch `docs/architecture-and-layout`). Audit: the architecture was described in
  four places, each partly, with no overview and no map of the code. New `docs/architecture.md`: the parts and ports
  (with a diagram), who owns which data, the flows through the real classes (search, type-ahead, index build), the
  contract chain, errors, the layers and a "where to look" table. Stale text fixed: the DataSources README said "no
  schema, seed data or index yet"; the API README had a "Planned tasks" list of finished work; `AGENTS.md` named
  `feature/search-poc` as the current branch, listed done steps as open and omitted `api-contract.yml`; the
  frontend docs said `useSearch` and `useSearchUrl` had only browser tests. Missing text added: the root README layout
  table (docs, compose, requirements, CI), the API package table (`CategoryMatcher`, `IndexService`, `SynonymRules`,
  `CategoryRepository` and more), a frontend folder table. Finding: no test enforces the API package rules (the
  frontend rules are lint rules); they are kept by review.
- 3.19.02 (2026-12-15): The log moved from AGENTS.md to this file (branch `docs/architecture-and-layout`). Nothing in the project requires a
  changelog (`Requirements.md` asks for the README, the code, and a talk about decisions and trade-offs), and the log had
  grown to two thirds of AGENTS.md. The 78 entries moved unchanged. AGENTS.md keeps the agreements and the decision
  table, and one line that points here. Entry dates were also corrected to the dates of their commits.
- 3.20.00 (2026-12-15): Merged [PR #20](https://github.com/xanderyzwich/Enterprise-Search/pull/20) (branch `docs/architecture-and-layout`).
- 3.20.01 (2026-12-15): Documentation site at `/docs/` of the frontend (branch `docs/site`). `site/` copies the 16 markdown files
  of the repository (the list is in `site/eleventy.config.js`) and builds them with 11ty and Tailwind: a side list, previous and
  next links, the Mermaid diagrams (the script is copied from the package, so no network is used), and this changelog newest
  first with each entry folded. A link to a file that is not a page goes to GitHub. The frontend image builds the pages in
  a new stage, and nginx serves them at `/docs/`. For that, the build context of the image is now the repository root, with a root
  `.dockerignore` that sends only `Frontend`, `site` and the markdown files, and `Frontend/.dockerignore` is gone. The header of the
  app has a plain **Docs** link (a router link would stay in the single-page app). `AGENTS.md` is a page, at `/docs/AGENTS/`.
  The pages have no tests, on purpose. The README has two new sections: the site, and how the project was built with an agent.
  Decisions: system fonts (the app loads Geist from Google Fonts at run time, the docs make no outside request); changelog titles
  are the first sentence, cut at 85 characters, with the full text in the folded part.
- 3.20.02 (2026-12-15): Versions in the changelog (branch `docs/site`). Every entry has a version and a date, and the
  versions are written in the file, so the site does not make them (it shows them, with a heading for each major). The
  version of an entry is the state of `main` when it was written: the minor counts the merged pull requests and the
  patch counts the entries since. The merge of each pull request has its own `x.N.00` line with a link. The majors are
  1.6.00 (the first search), 2.8.00 (vehicle lists, type-ahead) and 3.16.00 (the precision work). The numbers come from
  the git history: for each entry, the first merge that contained it. The "(later)" marks were dropped, because the
  version gives the order. `AGENTS.md` is published at `/docs/AGENTS/`.
- 3.20.03 (2026-12-15): The architecture document covers the documentation site (branch `docs/site`). The diagram has a Docker
  box around the four containers (the docs pages sit inside the frontend one), with the `/docs/` branch of nginx, the table of parts has the site, and a new section says how it is built (the `docs` stage of
  the frontend image), served (the `/docs/` location before the app fallback), styled (two copies of the theme colours) and
  run in development. The "Where to look" table points to the page list and to the nginx file.
- 3.20.04 (2026-12-15): The amber terminal theme of the docs also styles the app (branch `docs/site`). The colours are
  the ones of coreydmccarty.dev and the datapy docs, written as tokens in `Frontend/assets/css/tailwind.css` and
  `site/styles/site.css` (change both or neither). The font is IBM Plex Mono from the npm package in both, so the Google
  Fonts request of the app is gone. The part highlights and the in-stock text have colours for the dark background, and
  the search page heading is amber. In the docs sidebar the group headers are amber and the current page is light blue.
  Task lists show as checkboxes. Lint, type check and all 88 + 461 + 33 tests pass.
- 3.21.00 (2026-12-15): Merged [PR #21](https://github.com/xanderyzwich/Enterprise-Search/pull/21) (branch `docs/site`).
- 3.21.01 (2026-12-15): The root README has only what the exercise asks for (branch `docs/readme-restructure`). It had 247 lines, and
  now has the setup, the architecture, the sample queries and 12 key decisions, with a link to the full list. The rest moved
  to pages: `docs/decisions.md` (the full decision text, unchanged except links), `docs/testing.md` (the tests and how
  relevance is checked), `docs/ci.md` (the hook, the workflows and the contract checks), `site/README.md` (the
  documentation site) and the layout table in `docs/architecture.md`. The README also has the architecture diagram (with the Docker box). The 12 items keep the mechanisms that show the
  reasoning (the post-filter facets, the nested fitment, the liveness check, the known-failure test), and each has a
  place in the full list. The four new pages are in the site's page list. Every relative link and anchor in the
  markdown files was checked.
- 3.21.02 (2026-12-15): Consistency check of all README files (branch `docs/readme-restructure`). Versions, ports, counts, file and script
  names and every sample query of the README were checked against the code and the live system. Three stale lines were wrong
  and are gone with the other "Status:" footers (five files): the API README said suggestions were not built, the Frontend
  README said there were no frontend tests, and the Elasticsearch README said that search came next. The footers repeated the
  README, this file and the backlog, and went stale. The Frontend README now describes the theme and the font.
- 3.22.00 (2026-12-15): Merged [PR #22](https://github.com/xanderyzwich/Enterprise-Search/pull/22) (branch `docs/readme-restructure`).
- 3.22.01 (2026-12-15): The open questions are answered (branch `docs/close-open-questions`). The system is built beforehand and demonstrated from the
  owner's machine, with no cloud deployment, and hybrid search is out of scope. `AGENTS.md` and the working notes of
  `Requirements.md` say so, `docs/decisions.md` and the README say that the demo runs locally, and the "Google Cloud sketch"
  is removed from the optional next steps. The remaining backlog items need no further work.
- 3.23.00 (2026-12-15): Merged [PR #23](https://github.com/xanderyzwich/Enterprise-Search/pull/23) (branch `docs/close-open-questions`).
- 3.23.01 (2026-12-15): One top bar for the app and the docs (branch `feature/top-bar`). The bar is the one of the author's other sites: a status strip
  (`~/enterprise-search`), then a shell prompt (`corey@mccarty.dev:~/enterprise-search$`) with a blinking cursor, the
  links (search, docs, github) and the current one in amber. It is the header of `Frontend/app.vue` and the header of the
  docs layout. The docs lose the sticky bar and the "Back to search" link (the nav has "search") and get a footer with
  the source, issue and edit links. The theme file of the author's site is not loaded, so the pages need no network. The
  colour tokens `green` and `cyan` and the cursor animation are written in both stylesheets, like the other tokens.
- 3.23.02 (2026-12-15): The docs are built by a workflow and published to GitHub Pages (branch `feature/top-bar`). `.github/workflows/site.yml` builds the site on a pull
  request (a missing page fails the check) and deploys it from `main`. Two build variables: `DOCS_BASE` (where the pages are
  served: `/docs/` in the image, `/<repository name>/` on Pages) and `DOCS_MODE` (`public` leaves out the top bar's link to
  the search). The base path is the name of the repository, and the repository setting Pages > Source must be "GitHub
  Actions". Both builds were checked: in the public build all 987 root-relative addresses are under the prefix.
- 3.24.00 (2026-12-15): Merged [PR #24](https://github.com/xanderyzwich/Enterprise-Search/pull/24) (branch `feature/top-bar`).
- 3.25.00 (2026-12-15): Merged [PR #25](https://github.com/xanderyzwich/Enterprise-Search/pull/25) (branch `docs/redact-exercise-source`).
- 3.25.01 (2026-12-16): The API code is easier to read (branch `refactor/api-readability`). No behaviour change. A stream chain with two or more calls puts each call on its own
  line. A condition with several tests is a named `boolean` before the `if` (for example `retryCanWork`, `hasPriceRange`). A blank line separates the chunks of a
  method: a declaration stays with the code that uses it. Long lambdas and calls became small named methods: the two tests of `SuggestionService.offered()`,
  the search request of `PartSuggester`, and `toItem`, `toFacet`, `toVehicle`, `toRelaxation` and `fitmentSource`. A chain of tests before a `?` is a named `boolean` (`hasVehicleData`, `noSortGiven`). A method with a long parameter list has a blank line before its first statement. The random number of the seed generator is still drawn only when there is
  a next generation. `API/docs/code-structure.md` has the rules. Checked: all 461 API tests pass (286 golden queries), the search request of the suggester is
  identical for five test texts, `openapi.json` is unchanged, and the seed files, generated again, are identical byte for byte.
- 3.25.02 (2026-12-16): One rule decides whether an Elasticsearch error is an outage (branch `refactor/api-readability`). `IndexUnavailableException.from` and `unreachable` replace the copies in `PartSearcher` and `PartSuggester`. No behaviour change: 5xx, 429 and 404 are outages, anything else stays a plain error.
- 3.25.03 (2026-12-16): The index field names are constants (branch `refactor/api-readability`). `IndexFields` lists them, and `PartSearcher` and `PartSuggester` use it instead of string literals, so a rename is a change in one place. A stray doc comment in `PartSearcher` is back above the constant it describes. No behaviour change.
- 3.25.04 (2026-12-16): One `blankToNull` (branch `refactor/api-readability`). `SearchService` and `VehicleService` each had a private copy. `Strings.blankToNull` in the service package replaces both. No behaviour change.
- 3.25.05 (2026-12-16): `PartDocument` is written as it is (branch `refactor/api-readability`). The 35 lines of `put` calls in `source()` and `fitmentSource()` are gone, and the bulk request gets the record. Six components have a `@JsonProperty` name. The JSON of three sample documents is the same as before (values and field order). A new test checks that every field name is one of `IndexFields`.
- 3.25.06 (2026-12-16): The text query is one method for each clause (branch `refactor/api-readability`). `textQuery` in `PartSearcher` lists the clauses, and `partNumber`, `partNumberStart`, `words` and `phrase` build them. The query is the same as before for 16 test inputs (four texts, relaxed or not, with and without category boosts).
- 3.25.07 (2026-12-16): `SearchService.search()` reads as a list of steps (branch `refactor/api-readability`). The facet mapping, the metrics and the log line are the methods `toFacet`, `recordMetrics` and `logSearch`. The log line and the metrics are the same as before.
- 3.26.00 (2026-12-16): Merged [PR #26](https://github.com/xanderyzwich/Enterprise-Search/pull/26) (branch `refactor/api-readability`).
