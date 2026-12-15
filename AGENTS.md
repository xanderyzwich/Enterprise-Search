# AGENTS.md

Working agreements and running notes for this repository. Humans and coding agents
should read this before making changes, and update it when a decision is made.

- Requirements (source of truth): [Requirements.md](Requirements.md)
- Original exercise text: `Retail_Search_Take_Home_Exercise.docx`
- Deliverable documentation: [README.md](README.md)

## Project summary

Retail product search proof of concept over a synthetic catalog of 50,000 auto-part
SKUs. Evaluation weights functionality, search relevance, architecture, code quality
and reasoning, not the number of optional features.

## Git workflow

- **Atomic commits.** Each commit is one logical change that builds and passes tests
  on its own. Do not mix unrelated changes, and do not leave a commit that only
  "fixes the previous one" unless the previous one is already pushed.
- **Amend to correct.** While iterating on a change, amend the commit instead of
  stacking fix-up commits. A distinct change gets a new commit.
- **Never amend or rebase pushed commits.** Once a commit has been pushed, it is
  final. Correct it with a new commit.
- **Branches.** Work happens on feature branches, never directly on `main`. The owner merges the pull
  requests.
- **Clean tree before switching branches.** Never discard uncommitted changes you did
  not make.
- **Lint before committing.** For frontend changes run `npm run lint` in `Frontend/` and
  confirm 0 errors. Do not fix unrelated warnings in the same commit. The API has no
  linter yet.
- **CI on pull requests.** `.github/workflows/frontend.yml` runs lint, the type check, the unit tests,
  `api-contract.yml` checks that `API/openapi.json` and the frontend types are up to date, and
  `api.yml` runs the API tests (`./mvnw verify`, which starts its own Postgres and
  Elasticsearch with Testcontainers). Each runs only when files in its own project (or its
  workflow file) change (the API workflow also watches `DataSources/Postgres/migrations/` and
  `seed/`, because its tests read them), so a change to one project does not run the other's checks. CI is
  deliberately light: it has no smoke test of the whole stack. Keep these commands
  the same as the local ones. When you add a check to the lint rule or a new test command, add it to
  the workflow in the same commit.
- **No remote writes by agents.** Agents do not push, create remote branches, or run
  any write command against a remote. The owner pushes.
- **Commit messages.** A short imperative subject line; add a body when the reason is
  not obvious. Agent-made commits end with the co-author trailer the tooling provides.

## Writing style

- The root README is for interviewers. Keep it short.
- Write it in simplified technical English (ASD-STE100 style): short sentences (about 20
  words), one idea per sentence, active voice, imperative steps, one term for each
  concept, and no idioms. Technical nouns and verbs stay as they are.
- The root README explains only the default run (`./run.sh`) and links to the project
  READMEs. Other run options belong in the README of the project they affect; remote
  stores and variables belong in `config/README.md`. Update the README in the same
  commit as the change it describes.
- Project READMEs can hold more detail, but use the same plain style.
- Write "frontend" as one word, to match the `Frontend/` directory. `Requirements.md`
  keeps the exercise's own wording ("front end").

## Code structure

For the big picture (the parts, the flows, who owns which data), read [docs/architecture.md](docs/architecture.md).

Before you add, move or rename a Java class, read
[API/docs/code-structure.md](API/docs/code-structure.md). It holds the package rules: layers by role, one name for one meaning (`dto`, `entity`, `exception`,
`advice`, `config`), and a restructure is a pure move. Update the package table in
`API/README.md` in the same commit.

Before you add, move or rename a frontend file, read
[Frontend/docs/code-structure.md](Frontend/docs/code-structure.md). It holds the layers (pages and components,
composables, API client, plain code), explicit imports, and the composable and test rules. The layer rules are
enforced by `Frontend/eslint.config.mjs`. Update `Frontend/README.md` in the same commit.

## Data rules

- All catalog data is synthetic. No real retailer data, names, part numbers, code or
  documents (the exercise forbids proprietary data).
- Part manufacturers, part numbers and fitment are invented.
- The vehicle set and the category tree are fixed, committed resource files.
- The dataset is generated once by code in this repository, and the output is
  committed. A test regenerates the data and compares it with the committed files.
- Generation is deterministic: fixed seed, no random UUIDs, no `now()` timestamps,
  no reliance on hash iteration order.

## Decisions so far

| Decision | Choice | Notes |
|---|---|---|
| Frontend | Vue 3 with Nuxt 3.21, SPA mode (`ssr: false`), npm | Exercise allows any modern framework. Nuxt 4.7 needs Node 22.22.3+ (installed: 22.12), so 3.21 for now |
| Frontend lint | ESLint 9 via `@nuxt/eslint`; Stylelint 17 with `stylelint-config-standard` and `stylelint-config-recommended-vue`; `npm run lint` | ESLint 10 and Stylelint 18 need Node 22.13 and 22.22; installed is 22.12 |
| API address | Browser calls `/api/...`; the prefix is stripped by the Nuxt dev proxy or nginx | No API address in the build, no CORS |
| API | Spring Boot, JPA/Hibernate | |
| Search engine | Elasticsearch (pinned version, security off locally) | OpenSearch only as a fallback |
| System of record | Postgres in Docker Compose, schema via Flyway (`DataSources/Postgres/migrations`) | H2 file mode considered and set aside |
| Search pattern | Search returns ids, then hydrate from Postgres in one batched query | Preserve search order, skip missing rows |
| Index deploys | Versioned indices behind an alias | Same indexer used for seeding and reindexing |
| API build | Spring Boot 4.2.0, Java 21, Maven wrapper, jar packaging | Elasticsearch via Boot's Elasticsearch starter, not Spring Data |
| Configuration | Environment variables read from a config file (`config/local.env` default, `CONFIG_FILE` to override); `config/remote.env` git-ignored | Variable names are the contract for scripts and the API: `POSTGRES_*`, `ELASTICSEARCH_*` |
| Run modes | Each store has `*_MODE=local|remote`, independent of the other. Apps run in containers (`start.sh`) or locally with watch (`dev.sh`) | Dev mode works against local or remote stores |
| Scripts | Bash. Per app: `start.sh` (as deployed), `stop.sh`, `dev.sh` (watch). Root `run.sh`/`stop.sh` choose which to run | A store in remote mode is skipped by start/stop |
| Migrations | `DataSources/Postgres/migrate.sh` runs the Flyway container (12.11.0, same as the API's test dependency) as `POSTGRES_MIGRATE_USER`; `run.sh` runs it for a local database only. The API has Flyway as a test dependency only | API runs as a restricted user against remote stores. Constraints cover one row or key; rules across rows are checked by the validation test. One migration file in the project so far (`V1`); new changes get a new file, never an edit |
| Health and metrics | Actuator. Liveness `/livez` (no dependencies) and readiness `/readyz` (Postgres, Elasticsearch) on the public port; health details, info, metrics and Prometheus on a separate management port (8081) that the proxy does not reach | Liveness checks no store, so an outage does not restart healthy instances. `env`, `heapdump`, `shutdown` stay off |
| API dev mode | Spring Boot DevTools (runtime, optional) | Restarts on class changes; not in the packaged jar |
| Local database setup | `DataSources/Postgres/setup.sh`: start the container, migrate, load the catalog (skipped when SKUs exist; `--reload` forces it). `run.sh` calls it | Shows a spinner and elapsed time for each slow step and a progress bar for the load (it follows the `\echo LOAD <table>` lines of `load.sql`); plain lines when there is no terminal; on failure shows the step's output, then a last line that names the failed step (`run.sh` adds that nothing else was started). Helpers in `DataSources/progress.sh`. The Elasticsearch, API and frontend scripts still print Docker's own output |
| Seed generator | Built. Java command-line program inside `API/` (`API/scripts/seed.sh`, JDK only, no Spring); default 50,000 SKUs, seed 42; output is gzipped CSV in `DataSources/Postgres/seed`, committed | Application-first and spec-driven: pick a category and an application (make, model, years, engines), create the OEM SKU, then 2 to 6 aftermarket alternatives; all share `interchange_group_id`. One spec file for each leaf category, `SplittableRandom` with a fixed seed, `--seed`, `--count` and `--out` options. A new seed, count or spec makes new parts. No Datafaker: the domain data comes from the specs |
| Brands and fitment | OEM and aftermarket brands; one `<Make> OEM` brand for each make; fitment as scopes (make, model, year range, optional engines) that expand to `fitment` rows; universal parts flagged and have no rows | All rules, with ids, are in [docs/data-rules.md](docs/data-rules.md). A validation test checks them, so the rules hold however the data is made. No sister makes in the vehicle set |
| Store experience | One store ("here") and one warehouse. Search results show price, category, part number (the SKU code) and on-hand stock. A "Check warehouse inventory" button on a result opens a modal that loads the warehouse count on demand (`GET /api/sku/warehouse-check/{code}`). A search for a vehicle's brake pads lists every part that fits. Alternatives of a SKU are the other SKUs in its interchange group, so an "alternatives" modal is cheap (optional) | Stock is live data: the index returns ids, and the API reads stock from Postgres with the records. A part detail page is optional. Searching by another brand's part number (interchange) is possible through the group and is a stretch goal |
| Vehicle set | `API/src/main/resources/seed/vehicle_generations.csv`: 8 real makes, 32 models, 95 generations (2010 to 2024), expanded to 814 vehicles (year by engine) | Real public make and model names; generation years and engines are approximate. Fitment follows generations |
| Category tree | `API/src/main/resources/seed/categories.csv`: 12 groups, 81 leaf categories, two levels | Path key such as `brakes/brake-pads` |
| Setup | Docker is the only prerequisite; one command starts everything | Document `vm.max_map_count` for Linux and WSL2 |
| Search behavior | A chosen vehicle is a strict filter: the part fits it or is universal, with no score boost. Text: a part number match beats name, then brand, category and description. One or two words must all match, more words 75% (a synonym group counts as one word). Only ACTIVE parts. Facets (category, brand, brand type, price ranges) use a post filter, so each facet leaves out its own filter. Equal scores sort by price, then id | Chosen by the user: the vehicle filter. Paging stops at 10,000 results. The prefix of a part number requires all its pieces |
| Boilerplate | Lombok (annotation processor, not in the jar). `@RequiredArgsConstructor` with `final` fields for injection, `@Slf4j` for loggers, `@Getter` and a protected `@NoArgsConstructor` on the read-only JPA entities. Records stay plain. Not used: `@Value` (it clashes with Spring's), field `@Autowired` in main code | Chosen by the user to cut boilerplate. Constructor injection through Lombok keeps fields `final` and classes easy to build in a unit test. A class keeps its own constructor when it does work in it (`IndexService`, `IndexStartupRunner`). Tests still use field `@Autowired` |
| Frontend UI | Native HTML first (form validation, `<select>`, `<details>` with checkboxes and radios, `<dialog>` for the warehouse count), then shadcn-vue for styled building blocks (Button, Input, Label, Badge, Card, Alert, Skeleton), custom components only when needed. Two pages: `/` (form, category shortcuts) and `/search` (filters with counts, single-column wide cards). The URL holds the whole search state. The model year box accepts only four digits | Chosen by the user. shadcn-vue is installed with the CLI, pinned to `shadcn-vue@2.7.0` (newer needs Node newer than the 22.12 installed). `components/ui` and the generated Tailwind theme are vendored: not linted. Make, model and engine are dropdowns from `GET /vehicle/options` (top-down: all makes, the models of the make, the engines of the make and model; a year narrows all; one request each time a choice changes, chosen over sending a make/model/engine tree); the search box has type-ahead from `GET /search/suggestions` (shadcn `Combobox`, because a `<datalist>` cannot group lines or match part numbers). Highlights are rendered by `HighlightedText`, which builds text nodes and `<mark>` elements from the escaped string. There is no `v-html` (PR #10) |
| OpenAPI and frontend types | Code-first. springdoc 3.2.1 describes the controllers; `API/openapi.json` is committed; `Frontend/types/api.generated.ts` is made from it with `openapi-typescript`; `Frontend/types/api.ts` re-exports the names the pages use. Three scripts (`API/scripts/generate-openapi.sh`, `Frontend/scripts/generate-types.sh`, `./sync-api-types.sh`) and a pre-commit hook in `.githooks` (turn on with `git config core.hooksPath .githooks`) that runs only when API code or the generated files are in the commit, regenerates both files and adds them to the commit. A spec failure blocks the commit. CI checks both files as two separate checks in `api-contract.yml` (no path filter, so they can be required branch checks) | Chosen by the user. A spec test (`OpenApiSpecTests`, web layer only, mocked services, no containers, about 4 s) fails when `openapi.json` is stale; `-Dopenapi.write=true` rewrites it, and only when the content changed. Fields are required unless listed in `OpenApiConfig.OPTIONAL_FIELDS`; enums are declared with `allowableValues`; error bodies are described by `ProblemResponse` (the real body is a Spring `ProblemDetail`); the server URL is `/api`. The generated files are committed because the frontend image builds from `Frontend/` only. `/v3/api-docs` is enabled in the running API (it is the public contract; switch off with `springdoc.api-docs.enabled=false`) |
| Outages | A data store that cannot answer gives 503 with problem details, `Retry-After: 5`, `code` and `retryable`. Elasticsearch: connection failure, 5xx, 429 and 404 (no index). Postgres: connection failures. Other Elasticsearch errors (such as 400) stay 500 so a bug is not hidden. Each 503 logs one error line with the query and root cause, and counts `api.unavailable{code}` | Chosen by the user, to log the 503 and tell the frontend what is happening. Checked with Elasticsearch stopped under a running stack: 503 in 1 second, recovery about 22 seconds after restart, no API restart |
| API paths | Nouns are singular when the path addresses one item, and the identifier is the last segment: `GET /api/sku/warehouse-check/{code}`. A collection result has no id: `GET /api/search`. The frontend proxy removes `/api`, so the controllers map `/search` and `/sku/warehouse-check/{code}` | Chosen by the user. REST convention is often `/skus/{code}/warehouse`; this keeps one rule for every endpoint |
| API package layout | Layers by role: `controller` (the endpoints) with `controller.dto` (the response records, which OpenAPI describes), `controller.advice` (the error handler), `config` (OpenAPI setup), `service` (with `service.dto` for the business records such as `Part`, and `service.exception`), `postgres` (`postgres.repository` for the Spring Data repositories and `postgres.entity` for the JPA entities), `elasticsearch` with `index` (index and alias management, `index.entity` for stored documents), `search` (queries, `search.dto` for the query and result records) and `exception`. Calls go down only | Each layer owns its types and the service maps between them. `entity` means something stored and `dto` means data passed in or out, in every layer. Inside `elasticsearch`, `search` may use `index`, never the reverse. A store package never imports a service. Chosen by the user over a package-by-feature layout. The generator stays in `seed` |
| Search index | One document per SKU. `fitment` is `nested` (one object for each vehicle) so make, model and year match on the same vehicle. Stock is not indexed. Versioned index behind alias `parts`; the API builds it (`IndexService`), at startup if the alias is missing | `dynamic: strict` mapping. Synonyms apply at search time only (`synonyms.txt`). Name and part number have edge-ngram sub-fields for type-ahead. A failed rebuild deletes the new index and leaves the alias alone; an empty catalog is refused. No Spring Data Elasticsearch: the official client sits behind `PartIndex` |
| Seed data | Generator in repo, run once, output committed (gzipped CSV or JSONL) | Not a database dump or Elasticsearch snapshot |
| Priority | Relevance over feature count | Build an evaluation query set with expected top results |
| Stretch | Hybrid or vector search | Only after lexical search is measured |

## Repository layout

- `Frontend/` Vue 3 / Nuxt app: `scripts/` (`dev.sh`, `start.sh`, `stop.sh`), Dockerfile, compose file
- `API/` Spring Boot app: `docs/code-structure.md` (the package rules), `scripts/` (`dev.sh`, `start.sh`, `stop.sh`, `seed.sh`, `jdk.sh`, `generate-openapi.sh`), Dockerfile, compose file
- `DataSources/Postgres/` container scripts, compose file, `setup.sh` (container, schema and catalog with progress), `migrate.sh`, `migrations/`, `load.sh` and `seed/` (generated catalog)
- `DataSources/progress.sh` spinner and progress bar helpers for scripts
- `DataSources/Elasticsearch/` container scripts and compose file. The index itself (mapping,
  analyzers, synonyms) lives in `API/src/main/resources/search/`, because the API builds it
- `docs/` the architecture overview (`architecture.md`) and the data rules (`data-rules.md`)
- `Requirements.md` the requirements (with working notes), and `Retail_Search_Take_Home_Exercise.docx`, the original exercise
- `.github/workflows/` CI (`api.yml`, `api-contract.yml`, `frontend.yml`), and `.githooks/pre-commit`, which keeps the OpenAPI file and the frontend types in step
- `BACKLOG.md` upcoming work (move an item to "Done" with the pull request that did it)
- `config/` `local.env` (defaults), `remote.env.example` (template) and a README that
  lists every variable and explains remote stores
- `run.sh`, `stop.sh`, `test-all.sh` (every test: frontend, API, browser), `compose.yaml` at the root

## Original plan, and what is left

Roughly in order:

1. ~~Settle the fixed vehicle set and category tree.~~ Done: see `API/src/main/resources/seed/`.
2. ~~Data schema.~~ Done: `V1__create_schema.sql`, `migrate.sh`, Flyway starter removed from the API.
3. ~~Seed generator.~~ Done: `API/scripts/seed.sh` makes 50,000 SKUs in about 3 seconds, as gzipped CSV in
   `DataSources/Postgres/seed`; `load.sh` loads them (`run.sh` does it for a local database);
   `SeedRules` and `CommittedSeedDataTests` check the cross-row rules. Cut from the first version to
   keep the project on schedule: `fitment_groups.csv` (cross-model fitment), aftermarket SKUs that
   fit more than the OEM part, and the range checks (F8, I2 to I4). Plant the hand-written golden
   groups when the relevance tests are written.
4. ~~Elasticsearch mapping and analyzers, indexer with alias swap.~~ Done: `API/src/main/resources/search/`
   (mapping, analyzers, synonyms), `IndexService` (batched read from Postgres, versioned index,
   count check, atomic alias switch, keeps the last two indices), startup mode
   `SEARCH_INDEX_ON_STARTUP`, `IndexServiceTests`. 50,000 SKUs index in about 9 seconds (28 MB).
5. API endpoints: ~~search with facets, warehouse check~~ done (`SearchController`, `SkuController`,
   `PartSearcher`, `SearchService`, 86 tests). Suggestions and the vehicle lists are done too. Not built: a single-SKU endpoint and the alternatives of a part. Observability
   status: debug mode done (request JSON and `took`; no per-hit explanations); one log line for each
   search done (plain key=value text, no request id or hydration time, not Boot structured logging);
   metrics done (`search.requests`, `search.zero.results`, `search.stale.hits`; no hydration time);
   index health check and `InfoContributor` NOT done. The original list:
   - Search debug mode (`?debug=true`): return the Elasticsearch query that was built, the
     `took` time and per-hit score explanations. It shows why a part ranked where it did.
   - One structured log line for each search: query text, filters, hit count, Elasticsearch
     `took`, hydration time and a request id. Use Boot's structured logging
     (`logging.structured.format.console`).
   - Custom metrics: search latency, zero-result count and hydration time.
   - Search health: the alias exists and points to a populated index, and the Elasticsearch
     document count matches the Postgres SKU count (report drift).
   - An `InfoContributor` for `/actuator/info`: seed data version, live index name behind
     the alias, document count and build time of the index.
   - Add a short "how to observe it" section with a few `curl` commands to the API README.
6. Type safety end to end:
   - Frontend: `typescript`, `vue-tsc` and a `typecheck` script (`nuxt typecheck`): DONE
     (2026-12-11), and CI runs it. Still to do: mention it next to lint in the commit rule.
   - API types: DONE (2026-12-11, see the OpenAPI decision). The typed client (`openapi-fetch`) is done too (PR #10). Contract-first (hand-written
     `openapi.yaml`, code generated on both sides) is the alternative that was not chosen.
7. ~~Search UI, then the relevance evaluation set and results.~~ Done: the search screen, and the golden queries
   (`GoldenQueryTests`, PRs #12 to #16).
8. Reach goal: actuator pages in the frontend. The route `/api-health/*` maps to the
   actuator endpoints with the same name (`/api-health/health`, `/api-health/info`,
   `/api-health/metrics`, `/api-health/metrics/<name>`). Each page shows the current
   values and has a refresh button that fetches fresh data. A navigation list links to
   every page. Constraint: the management port (8081) is not reachable from the browser on
   purpose. Add a narrow route for it: nginx and the Nuxt dev proxy forward only
   read-only `GET` requests for an allow-list (`health`, `info`, `metrics`), and never
   `env`, `heapdump` or `shutdown`. Decide then whether to show `prometheus`, which is
   long text. Show a clear "unavailable" state when an endpoint fails.
   Protect the pages with a login that the server enforces (a frontend-only login only hides
   links). Use Spring Security HTTP Basic on the management routes only, so `/livez`,
   `/readyz` and the search endpoints stay open. Read `ADMIN_USER` and `ADMIN_PASSWORD` from
   the config file: dev defaults in `config/local.env`, real values only in the git-ignored
   `remote.env`. The frontend login page keeps the credentials in `sessionStorage`, sends an
   `Authorization` header and returns to the login page on a 401. Add `loggers` (runtime log
   level) behind this login. State in the README that this is a POC login: one shared
   account, no lockout, no TLS locally, so TLS is necessary for any real deployment. Test:
   401 without credentials, 200 with them, `/readyz` still open.
9. Optional: `remote-sim` profile for exercising the remote path locally,
   hybrid or vector search, Google Cloud sketch.

## Out of scope (observability)

Prometheus, Grafana, ELK, alerting, distributed tracing and Spring Boot Admin. Each adds
containers or memory and breaks "Docker is the only prerequisite, one command starts
everything". `/actuator/prometheus` already shows how to connect them.

## Open questions

- Is the build done live in the interview, or beforehand and demonstrated?
- Is hybrid or vector search in scope?

## Log

Add one line per notable change or decision, newest last.

- 2026-12-11: Repository created; requirements, README skeleton and this file added.
- 2026-12-11: README updated with the planned architecture, request flow and key decisions.
- 2026-12-11: Added Frontend, API and DataSources (Postgres, Elasticsearch) directories.
- 2026-12-11: API scaffolded from Spring Initializr (Boot 4.2.0, Java 21, Maven wrapper,
  package `com.example.partsearch`). `./mvnw verify` passes with JDK 21: the generated
  `contextLoads` test starts real Elasticsearch and Postgres containers (about a minute
  on first run, while images are pulled). Running Docker needs the user in the `docker`
  group; a shell opened before the group was added needs a new login (or `sg docker`).
- Initializr's Testcontainers config pins Elasticsearch 9.3.3 and used `postgres:latest`.
- 2026-12-11: Postgres added to Docker Compose: root `compose.yaml` includes
  `DataSources/Postgres/compose.yaml` (one compose file per store). Image pinned to
  `postgres:17`, and the API's Testcontainers config now uses the same version.
  `docker compose` needed a credential-free Docker config here because
  `~/.docker/config.json` references a missing `docker-credential-desktop` helper.
- 2026-12-11: Elasticsearch added to Docker Compose
  (`DataSources/Elasticsearch/compose.yaml`): image `9.3.3` (same as the API tests),
  single node, 512 MB heap, security off and bound to localhost. Verified healthy with a
  green cluster. `vm.max_map_count` on this machine is already 1048576.
- 2026-12-11: Added `config/local.env`, `config/remote.env.example` and per-store
  `start.sh`/`stop.sh` scripts (replacing `.env.example`). Local mode starts the container;
  remote mode is a no-op. Tested: both stores start healthy, remote mode changes
  nothing, `--volumes` removes the data. Build order from here: root `run.sh`/`stop.sh`,
  API `dev.sh`/`start.sh`/Dockerfile, then the frontend scaffold. A `remote-sim`
  profile (stores locally with security on) is deferred until the remote path works.
- 2026-12-11: Added root `run.sh` and `stop.sh` (`--config FILE`, `--volumes`). They call
  each store's scripts and skip remote stores. Tested start and stop with `--volumes`.
  The API and frontend will be added to them as their scripts land.
- 2026-12-11: API reads `POSTGRES_*` and `ELASTICSEARCH_*` env vars (defaults match
  `config/local.env`); Flyway disabled in the API; `open-in-view` off; health shows
  component status. Added `API/dev.sh` (finds JDK 21+, polling recompile loop plus
  DevTools restart). Tested against local stores: health UP for db and Elasticsearch,
  a source edit triggered recompile and restart in under a second. The Flyway starter is
  still a dependency and can be removed when the migrate step exists.
- 2026-12-11: Added the API Dockerfile (multi-stage, JDK 21 build, JRE 21 run, non-root),
  `API/compose.yaml`, `API/start.sh`/`stop.sh`, and `API_PORT` in the config. Root
  `run.sh` now starts the API after the stores (`--dev` stops after the stores);
  `stop.sh` stops it first. Tested: full `./run.sh` gives a healthy API with db and
  Elasticsearch UP; a mixed config (Postgres "remote" at the Docker host address,
  Elasticsearch local) also works; `./stop.sh --volumes` leaves no containers or volumes.
  The built `enterprise-search-api:local` image (398 MB) is kept as a build cache.
  Set `COMPOSE_IGNORE_ORPHANS` in the scripts since each component runs its own compose
  file in one project.
- 2026-12-11: Frontend initialized by hand (Nuxt 3.21.11, Vue 3.5, npm, SPA mode) with a
  placeholder page that checks `/api/actuator/health` through the `/api` proxy. Tested
  against the running API container: the page serves and `/api/...` reaches the API with
  the prefix stripped. Lint is not set up yet.
- 2026-12-11: Added `Frontend/dev.sh` (Node version check, `npm ci` on first run, proxy to
  the API, `FRONTEND_PORT` in the config). Tested against the running API container:
  `/api/...` reached the API and editing `app.vue` triggered an HMR update. The frontend
  container and nginx are the next commit.
- 2026-12-11: Added the frontend container: multi-stage Dockerfile (Node 22 build with
  `nuxt generate`, `nginx:alpine` run), nginx template that forwards `/api/` to
  `API_UPSTREAM` (read at container start, Docker DNS so startup order does not matter)
  and falls back to `index.html`, `Frontend/compose.yaml`, `start.sh`/`stop.sh`; root
  `run.sh`/`stop.sh` now include it. Fixed `package-lock.json`: the first lock (npm 10.9)
  failed `npm ci` in the `node:22` image; it was regenerated with the image's npm and
  verified with both. Tested the whole stack in containers: page served, `/api` reaches the
  API, unknown routes fall back to the SPA, an unknown API path returns Spring's 404;
  `./stop.sh --volumes` leaves nothing running.
- 2026-12-11: Boilerplate audit for the first PR. A clean `git clone` runs `./run.sh` to four
  healthy containers, and `API/dev.sh` plus `Frontend/dev.sh` (fresh `npm ci`) work from
  it; everything started was stopped afterwards. Removed the empty Initializr metadata from
  the API pom. Docker group access and the Docker credentials problem are resolved on this
  machine (`~/.docker/config.json` deleted), so `sg docker` and a custom `DOCKER_CONFIG`
  are no longer needed. README setup rewritten; troubleshooting updated.
- 2026-12-11: Added frontend linting: `@nuxt/eslint` (ESLint 9, `eslint.config.mjs`) and
  Stylelint 17 (`.stylelintrc.json`), `npm run lint` and `lint:fix`. Both pass on the
  existing code and were checked to fail on a deliberately bad file (since deleted).
  `npm ci` works in the `node:22` image and with the local npm 10.9, and the frontend
  image still builds. Known noise on Node 22.12: an engine warning for
  `eslint-visitor-keys` and an ESLint ExperimentalWarning.
- 2026-12-11: Added the next-steps list above, including the TypeScript type-check setup and
  API-generated types, deferred until after the boilerplate PR.
- 2026-12-11: Audit of config, READMEs and ignore files: config keys, doc links and script
  names all resolve, no generated or secret files are tracked. Added editor and OS entries
  to the root `.gitignore` and noted in the API README that Flyway is switched off.
- 2026-12-11: Simplified the root README setup to the default run plus a table pointing to
  each project's README. Configuration and remote-store details moved to `config/README.md`.
- 2026-12-11: Root README rewritten for interviewers: short, simplified technical English,
  with the exercise's headings (setup, architecture, sample queries, key decisions). The
  Docker credentials note moved to `DataSources/README.md`. Added a writing-style rule.
- 2026-12-11: Aligned the project READMEs with the plain-language style (short, active
  sentences, bullets for lists) and wrote "frontend" as one word everywhere except
  `Requirements.md`. Fixed `Frontend/README.md`: it said `./run.sh` could run before
  `Frontend/dev.sh`, but that starts a frontend container on the same port.
- 2026-12-11: Added liveness and readiness probes (`/livez`, `/readyz`), a separate
  management port (`API_MANAGEMENT_PORT`, default 8081) for health details, info, metrics
  and Prometheus, and build info. Compose healthcheck and the frontend placeholder now use
  `/readyz`. Tests cover the probes, the port split and the endpoints that must stay off.
  Planned for the search work: a health check for the search alias and custom metrics
  (search latency, zero-result count, hydration time). Git commit in `/info` is not
  possible in the image build, which has no `.git`.
- 2026-12-11: Added the reach goal of frontend actuator pages (`/api-health/*`) to the next steps.
- 2026-12-11: Recorded the observability plan for the search work, the login design for the
  actuator pages, and what is out of scope.
- 2026-12-11: Added GitHub Actions workflows for pull requests: frontend lint and API tests,
  each limited to changes in its own project (no stack smoke test, to keep CI light). Not yet run on GitHub: the first run happens after the branch is pushed.
- 2026-12-11: Added the fixed vehicle set (`vehicle_generations.csv`) and category tree
  (`categories.csv`) in `API/src/main/resources/seed/`, with a README that describes the
  planned spec-driven generator. Closed three open questions (where the files live, which
  vehicles, what the tree contains).
- 2026-12-11: Wrote `docs/data-rules.md` (brands, SKUs, fitment, cross-references, generation).
  Decided: one invented `<Make> OEM` brand for each make, no sister makes, fitment as scopes
  that cover one generation, one model across generations, or a group of models. The rules
  are independent of the generator, and a validation test checks them.
- 2026-12-11: Added the schema (`V1__create_schema.sql`: brand, brand_make, category, vehicle, sku,
  fitment, part_number_xref), the migrate step (`DataSources/Postgres/migrate.sh`, Flyway
  container, own credentials `POSTGRES_MIGRATE_*`) and `SchemaMigrationTests`. Removed the Flyway
  starter from the API. `run.sh` migrates a local database and never a remote one. Corrected
  rule X3: an OEM number identifies one SKU, interchange numbers can repeat.
- 2026-12-11: Scoped the store experience: one store and one warehouse, on-hand stock in search
  results, warehouse stock in a modal on demand. Dropped interchange numbers and the
  `part_number_xref` table (rules X1 to X3) and the alternatives feature. Replaced them with an
  `inventory` table (one row for each SKU) and inventory rules I1 to I4. Amended the schema commit.
- 2026-12-11: Changed generation to application-first. Brought interchange back as one column,
  `sku.interchange_group_id`, not a table: a group is one OEM SKU and its aftermarket alternatives.
  Added rules IG1 to IG7 and changed S3 to a group-level price rule. Alternatives of a SKU are the
  other SKUs in its group. Amended the schema commit.
- 2026-12-11: Built the seed generator (`API/seed.sh`, `SeedGenerator`) and part specs
  (`part_specs.csv`, `part_archetypes.csv`, `brands.csv`). Generating 50,000 SKUs takes about 3
  seconds, and a 500-SKU set was too sparse for vehicle search (a 2015 Civic matched no filters), so
  the committed data is the full 50,000 SKUs, 440,000 fitment rows, as gzipped CSV (2.6 MB). Added
  `load.sh` and the `seed` compose service; `run.sh` loads an empty local database. Cut
  `fitment_groups.csv` from the first version. The validation test (`SeedRules`) checks the
  cross-row rules on generated and committed data. Fitted SKUs average about 10 vehicles, so
  rule F8 now says 5 to 40.
- 2026-12-11: Added `DataSources/Postgres/setup.sh` (start, migrate, load) with a spinner, elapsed time and
  a progress bar for the load, and `DataSources/progress.sh`. `run.sh` calls it. `load.sql` now prints
  one `LOAD <table>` line for each table. Flyway connection retries are down to 1 (a wrong password
  failed after 33 seconds, now a few). Follow-up: the other start scripts could use the same helpers.
- 2026-12-11: A failed setup step now ends with a message that names the step, and `run.sh` says that it
  stopped before starting anything else. Before, the last thing on screen was the raw error output.
- 2026-12-11: Built the search index. API packages are `postgres`, `elasticsearch`, `service`
  (controller comes with search). 50,000 SKUs give 488,174 Lucene documents (438,174 are nested
  fitment) in 28 MB, built in 9 seconds. Checked by hand on the real data: "brake shoe" finds
  brake pads, a 2015 Honda Civic brake-pad filter returns 25 parts, part-number prefix and
  type-ahead work, `/readyz` is UP. Open points: the `--reindex` flag and an admin endpoint were
  not built (startup mode only); the generator is still in `src/main`; synonyms were not
  checked against every category name.
- 2026-12-11: Built the search API: `GET /search` (text, vehicle, filters, facets, sort, paging, debug) and
  `GET /sku/warehouse-check/{code}`. Packages: `controller` (new), `service`, `postgres`, `elasticsearch`.
  Tests were requested with the API work: 86 in total. New ones use a shared `TestCatalog` fixture on
  real Postgres and Elasticsearch (searcher, service with live price and stale hits, HTTP contract and
  errors) plus unit tests for `SearchCriteria` and `IndexDefinition`. Checked by hand on the 50,000
  SKUs through the frontend proxy: 33 to 63 ms for a vehicle search. Found by tests: 75% of two words
  rounds down to one word, so short queries matched too much; now `2<75%`. Open points: ranking is not
  tuned (a vehicle search lists cheap aftermarket parts before OEM parts at equal score), no relevance
  evaluation yet, index health and info contributor not built, `/search` has no rate limit, and
  `debug=true` is open to every caller.
- 2026-12-11: Before the API PR: highlights now use the Elasticsearch html encoder (part text cannot inject
  tags; the frontend may render the highlight fields as HTML), and `q` is limited to 200 characters and each
  filter to 20 values. 88 tests.
- 2026-12-11: Added Lombok (see the Boilerplate decision). 189 lines removed, mostly entity getters and
  constructors. Metric descriptions in `SearchService` were dropped, because the meters are now looked up by name.

- 2026-12-11: 503 handling for index and catalog outages (see the Outages decision). 98 tests. Not covered by a real
  test: a Postgres outage (only the handler is unit-tested); the Elasticsearch outage was checked by hand.
- 2026-12-11: Built the frontend start: search form, results page, filters, warehouse dialog (see the Frontend UI
  decision). Added `universal` to the search items so a card can say "Universal fit". Checked in a real headless
  Chromium (Playwright, driven from a scratch script, not committed) against the full stack: 15 steps pass, including
  the year box, URL state, reload and back, filters, sort, the dialog, empty and 503 states and a 390 px screen.
  Found and fixed on the way: nginx redirected `/search` to `/search/` and dropped the port (a refresh or shared link
  would have failed); now the SPA shell is served for any non-file path, and a missing file under `/_nuxt/` is a 404.
  Open: no automated frontend tests (utils/search.ts is pure and easy to test); CI does not build the frontend;
  home shortcuts are the 12 largest categories, which looks arbitrary; type and fit tags rely on the API's `universal`.
- 2026-12-11: Added the OpenAPI flow (see the OpenAPI decision): springdoc, `openapi.json`, spec test, generator
  scripts, `.githooks/pre-commit`, CI drift checks, and generated frontend types replacing the hand-written ones.
  Found on the way: springdoc drops the default 200 response when any `@ApiResponse` is present (declare it);
  class-level `requiredMode` does not reach record fields (use the customizer); the generated types cover
  query parameters loosely. The pages type-check against the generated types (checked with `vue-tsc` from a temporary
  install; `vue-tsc` is not a project dependency yet). Open: a `typecheck` script in the frontend, a typed client.
- 2026-12-11: Added `npm run typecheck` (`nuxt typecheck`, with `typescript`, `vue-tsc` and `@types/node` as dev
  dependencies) and a CI step. It passes. Two fixes were needed in `nuxt.config.ts`: Node types for `process`, and a
  loose cast on `nitro` because the Nuxt config type does not list the documented `devProxy` option.
- 2026-12-11: Built the vehicle dropdowns and the type-ahead. API: `GET /vehicle/options` (Postgres, distinct values,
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
- 2026-12-11 (later): Reworked after review. The vehicle lists are top-down (the make list is never narrowed by a
  model; model and engine are disabled until their parent is chosen; changing a choice clears the ones below and
  empties their lists at once, so an old make's models cannot be picked while the new ones load). Enter now uses
  the default behavior of the list (picks the highlighted line); Escape then Enter searches the typed text. The
  type-ahead pause is 100 ms. The form is split into `SearchTextField` and `VehicleFields`, each making its own
  requests, held together by `SearchForm`. A nested make/model/engine tree was considered (real data: 814 vehicle
  rows, 8 makes, 32 models, 97 make/model/engine combinations, so it would be small) and rejected by the user in favor
  of one request for each choice, which also scales to a large catalog. Open: with a year typed, a make that has no
  car in that year disappears from the make list, which can surprise a shopper.
- 2026-12-14: Moved the response records (`SearchResponse`, `WarehouseCheckResponse`, `VehicleOptionsResponse`,
  `SuggestionsResponse`, `ProblemResponse`) from `controller` into `controller.dto`, at the user's request. A pure
  move: `openapi.json` and the frontend types did not change, 125 tests pass. There are no request records:
  every input is a `@RequestParam`. A new endpoint's response record goes in `controller.dto`. The records are
  public (the controllers are package-private), and the javadoc links to `OpenApiConfig` and `ApiExceptionHandler`
  became `{@code}` because those classes stay package-private in `controller`.
- 2026-12-14 (later): `ApiExceptionHandler` moved to `controller.advice` and `OpenApiConfig` to `config`, because they
  apply to every endpoint and are not endpoints. The user accepts a one-class package when it names a role. Both
  classes became public so `OpenApiSpecTests` (in `controller`) can `@Import` them; Java has no parent/child access
  between packages. The handler's test moved with it. Their members stay package-private. The spec is unchanged.
- 2026-12-14 (later): `elasticsearch` split by job and by kind, at the user's direction: `index` (`PartIndex`,
  `IndexDefinition`) and `search` (`PartSearcher`, `PartSuggester`), each with its own `entity` or `dto` below it, and
  `exception` for `IndexUnavailableException`. `PartDocument` is in `index.entity`, not directly in `index`, because a
  second index would bring its own documents. Naming rule used in every layer: `entity` is something stored, `dto` is
  data passed in or out (so the search query and result records are `dto`, not `entity`). `search` depends on `index`
  (the alias name), never the reverse. Tests moved to the package of the class they test.
- 2026-12-14 (later): The five JPA entities moved to `postgres.entity`; the repositories stay in `postgres`. Same rule as
  `elasticsearch`: `entity` is something stored. Entity scanning needs no setting, because Spring Boot scans from the
  application package down.
- 2026-12-14 (later): The three repositories moved to `postgres.repository`, so `postgres` holds two packages and no
  loose classes, like `elasticsearch`. Done at the user's request after the entities moved. Spring Data finds the
  repositories without any setting, because it scans from the application package down.
- 2026-12-14 (later): The `service` package got the same treatment: records (`Part`, `SearchCriteria`, `SearchPage`,
  `Suggestion`, `VehicleOptions`, `WarehouseStock`, `IndexResult`) in `service.dto` and the two exceptions in
  `service.exception`. `dto` is right for these because the rule is "data passed in or out of the layer". The rule
  is now written in the new "Code structure" section. `IndexStartupRunner` stays with the services.
- 2026-12-14 (later): The API's shell scripts (`dev.sh`, `start.sh`, `stop.sh`, `seed.sh`, `jdk.sh`) moved into
  `API/scripts/`, next to `generate-openapi.sh`, at the user's request. Paths inside them now go up one more level
  (`../../config/local.env`), the root `run.sh` and `stop.sh` call the new paths, and the pre-commit hook now watches
  only `generate-openapi.sh` and `jdk.sh` in that folder (any other script change no longer starts it). `Frontend/`
  and `DataSources/` keep their scripts at the top of their folders for now. The Dockerfile and compose file stay
  in `API/`.
- 2026-12-14 (later): The "Code structure" rules moved from this file to `API/docs/code-structure.md` (they are Java rules, so
  they live with the API; the frontend gets its own file if it needs one); this file now only points to it. Also removed five unused imports that the service move had added by mistake (the word `Part` or
  `Suggestion` matched a nested record of the same name). They never broke the build, because the nested type hides
  the import, and no store class imports `service`. Lesson for the next big move: check for unused imports after a
  scripted move.
- 2026-12-14 (later): Added `.editorconfig` at the root (UTF-8, LF, final newline, no trailing spaces, 2-space indent;
  Markdown keeps trailing spaces; `.cmd` keeps CRLF) and `API/.editorconfig` (tabs for Java and `pom.xml`, which is what
  the code already uses; `mvnw` untouched). It records the existing style and changes no code, apart from one missing
  final newline in `Frontend/assets/css/tailwind.css`. Import order is NOT in it: the files are not consistent
  (tests put static imports first, some blocks mix project and third-party imports), so an IDE layout rule
  would reshuffle files. No formatter or linter was added for Java, because there is no drift to fix.
- 2026-12-14 (later): Import order defined at the user's request (project imports above the libraries) in
  `API/.editorconfig` for IntelliJ and in `API/docs/code-structure.md`: `com.example`, then `java`/`javax`, then the
  libraries, then static imports; each block sorted by name; no star imports. Applied to 34 Java files by script (a
  pure reorder, no code change). This replaces the earlier note that import order was left out. Google Java Style was
  considered as a base and not adopted (see the answer in the session: it uses 2-space indent, one sorted import block
  and a 100-column limit, which would reformat every file and conflict with the tabs and the project-first order).
- 2026-12-15: Frontend restructure branch (`feature/frontend-structure`), step 1 and 2. Added Vitest (`npm test`, in CI)
  with 24 tests for the URL and formatting code, which closes the "no automated frontend tests" item above. Split
  `utils/search.ts` into `search-params.ts`, `vehicle.ts`, `format.ts` and `filters.ts` (`SearchParams` now extends
  `Vehicle`, so there is no circular import). Own code is imported explicitly (`imports.scan: false`); Vue and Nuxt
  functions and components stay automatic. Checked that the setting works: a missing import is now a type error.
  Internal imports (`~/`) come before libraries in the frontend, like the project-first order in Java.
- 2026-12-15: Frontend restructure, step 3. Rule: components do not call the network; composables do; one typed
  client (`api/client.ts`, `openapi-fetch` on the generated types) knows the URLs. `apiQueryFromParams` is typed with
  the generated `/search` query type. The vehicle-fitting rule moved from the component into a pure util
  (`fitVehicleToOptions`) with tests. `useSearch` returns `failure` (status and problem), because Nuxt wraps an error
  thrown in a data fetch and keeps ours only as `cause`; the end-to-end test of a failed search caught this.
  Composable tests mock the client and check late answers, failures and the typing pause (mutation-checked: removing
  the latest-answer guard makes them fail). Added Playwright end-to-end tests (`npm run e2e`, not in CI). They ran
  24/24 on the old build first, then on the refactored code, so they show the behavior did not change.
- 2026-12-15: Frontend restructure, step 4. `useSearchUrl()` owns the URL state (`params`, `update`, `newSearch`),
  and `chipsFor(params)` in `utils/filters.ts` builds the filter chips as `{label, patch}`, with tests. The pages keep
  layout and wiring only. Added end-to-end tests for the chips, the page reset and the category shortcuts, and ran
  them on the old build too (27/27 on both).
- 2026-12-15: Frontend restructure, step 5. Components are grouped by feature (`components/search/`,
  `components/results/`, `ui/`), with `pathPrefix: false` so names stay `<VehicleFields>`; `ui/` is left to the shadcn
  module. Fixed the mis-indented template of `SearchTextField`. Checked: Nuxt registers each name once, build and 27
  end-to-end tests pass. The dev log shows `Failed to resolve import "#app-manifest"` eight times; `main` shows it
  too, so it is a Nuxt dev message, not ours.
- 2026-12-15: Frontend restructure, step 6. Moved `dev.sh`, `start.sh` and `stop.sh` into `Frontend/scripts/`, like
  `API/scripts/` (paths, `run.sh`, `stop.sh` and the READMEs updated). Decision: the Dockerfile, `compose.yaml` and
  `nginx.conf.template` stay in `Frontend/`, like the API's, so both projects look the same (my first plan moved them
  to `docker/`). Checked: the scripts pass a syntax check, `stop.sh` and `start.sh` rebuilt a healthy container,
  all 27 end-to-end tests pass against it, and `dev.sh` starts the dev server and proxies `/api`.
- 2026-12-15: Frontend restructure, step 7. Replaced the two `v-html` uses in `PartCard` with `HighlightedText` and
  `utils/highlight.ts` (13 unit tests), and removed the lint suppressions. Reason: the API sends the raw part name,
  not escaped, when Elasticsearch gives no name highlight (`SearchService`), so `v-html` could run HTML from a part
  name. An end-to-end test with a hostile name fails on the old build and passes now (28/28). Open for the API:
  escape that fallback, or send the name and its marks separately.
- 2026-12-15: Frontend restructure, step 8. Added `Frontend/docs/code-structure.md` (layers, explicit imports,
  composables, components, tests, style) and ESLint layer rules in `eslint.config.mjs`: no network calls and no
  `~/api` imports in pages and components; `api/` below composables; composables not importing components; `utils/`
  without Vue or Nuxt (type imports allowed). Checked by planting a violation for every rule, which failed the lint
  with its message; the real code lints clean. A first run showed no errors only because the config was invalid
  (`group` must be an array) and my filter hid the crash: check exit codes, not only filtered output. Not enforced
  by lint, review only: import order (`~/` before libraries), since no import-order plugin is installed.
- 2026-12-15: API fix found during the frontend restructure. `SearchService` sent the raw part name as
  `highlightedName` when Elasticsearch gave no name highlight (a filter-only search), while a highlighted name is
  HTML escaped. The fallback is now escaped with `HtmlUtils.htmlEscape`, so `highlightedName` is always safe to show.
  A test with a name that holds HTML failed before the fix. The OpenAPI description of the field changed, so
  `API/openapi.json` and `Frontend/types/api.generated.ts` changed by one comment line. The frontend no longer
  trusts this either way (`HighlightedText`).
- 2026-12-15: Type-ahead now reads the alias rules (branch `feature/search-aliases`, first commit). Cause: typing
  "windshield" completed nothing, because the suggester used plain prefix fields and the synonym file only worked at search
  time, and the category check required the typed words to start the category's own name. New class `SynonymRules` is the
  one reader of `search/synonyms.txt`: the index gets the rules from it, and `alternatives(typed)` tells the suggester what
  else the typed text may mean (a term, the start of a term, or a term plus more words). Alias hits rank below direct hits
  (boost 0.5). `PartSuggestions` has a new `texts` field. The service offers a category when the typed words start its
  name, or, for an alias, when its name is inside the alias; plural endings are ignored in that comparison. A typed
  plural also tries the singular, because the prefix fields do not stem. Tests: `SynonymRulesTests` and
  `SuggestionServiceTests` need no containers; the endpoint tests cover `windshield`, an alias with an unfinished word, and a plural.
- 2026-12-15: Alias list expanded (branch `feature/search-aliases`, second commit). `search/synonyms.txt` now has about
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
- 2026-12-15: Browser tests after the alias change (branch `feature/search-aliases`). The test "a brand filter narrows the
  results" failed because "brake pads" now returns only pads (806; it used to mix in shoes), so the first filter checkbox,
  the "Brake Pads" category, no longer narrows anything. The test now picks a brand on purpose. Added a browser test for
  "windshield" (an old name completes to Wiper Blades). All 29 browser tests pass against the rebuilt containers.
- 2026-12-15: Golden queries (branch `feature/search-relevance`). `GoldenQueryTests` loads the committed 50,000-part seed
  into the test containers (`SeedCatalog`, COPY in the order of `load.sql`) and runs 207 lines of
  `golden-queries.tsv`: part types, extra words, part numbers, brand, vehicle and the 157 aliases. A line marked as
  known must fail, so a fix cannot go unnoticed. Seven known failures: the synthetic oil group (3), one extra word that
  no part has ("spark plug set", "engine oil filter"), and department names that are not searched ("suspension",
  "lighting"). Run needs JDK 21 (`~/.jdks/...`); the default `java` here is 8.
- 2026-12-15: Relevance fix 1, phrase bonus (branch `feature/search-relevance`). `PartSearcher.textQuery` adds two
  should clauses: `match_phrase` on `category.text` (boost 8) and on `name` (boost 3). The category bonus is larger
  because "Synthetic Oil Filter" holds the phrase "synthetic oil" in its name too. "synthetic oil", "synthetic motor
  oil" and "full synthetic" now rank the Synthetic Oil category first (before, Oil Filters). "synthetic oil filter"
  still gives filters. The 3 known marks are removed. 361 API tests pass (154 + 207 golden). The boosts are tuned
  on these queries only: change them with the golden queries running.
- 2026-12-15: Relevance fix 2, departments (branch `feature/search-relevance`). `category_group` got a `text` sub-field
  (`part_text` analyzers) and `category_group.text` (weight 1) joins the `multi_match`. "suspension" gave 0 results and
  gives 6,465 now; "lighting" 4,201; "electrical" 3,934. Cost to know: "engine" went from 924 to 6,368 results and
  "battery" from 1,379 to 1,565 (the whole department); the top results are unchanged. Needs a reindex (mapping change).
  Two known marks removed; 3 lines added. All API tests pass.
- 2026-12-15: Relevance fix 3, retry when nothing is found (branch `feature/search-relevance`). `PartSearcher.search`
  runs the query a second time with `minimum_should_match: "-1"` when the first finds 0 results and the text has two
  or more words. "spark plug set" and "tail light bulb" find their parts now. Decisions to review: (1) the response
  does not say that the search was relaxed (the debug JSON shows the second request); (2) "brake pds" (a typo) used
  to find nothing and now returns the brake parts; real misspelling handling needs fuzzy matching (BACKLOG.md);
  (3) "engine oil filter" is still a known failure: the alias "engine oil" counts as one word, so Motor Oil wins.
  All API tests pass.
- 2026-12-15: UI limits of the API (branch `feature/search-relevance`). Checked what the UI does with the three 400 cases
  of the API. Two were real: (1) the search box had no limit, so 201 characters gave an error; it has `maxlength` 200
  now (`MAX_TEXT_LENGTH`); (2) the pager counted all pages (35,600 results = 1,780 pages) and the API returns only
  the first 10,000 results, so page 501 and more gave an error. `pageCount()` stops at 500 pages and the results page
  says "Only the first 10,000 results can be shown". The third case, more than 20 filter values, is not guarded: a person
  would have to tick 21 boxes of one list (the lists hold up to 50 values). Not checked in the UI, a backlog item. Not covered: a URL typed by hand with
  `page=900` or a long `q` still shows the error alert (it is the right answer to a wrong URL). Unit test for
  `pageCount`, 2 browser tests; 31 of 31 browser tests pass on the rebuilt stack.
- 2026-12-15: Category specificity (branch `feature/category-specificity`). New `CategoryMatcher` (service layer):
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
- 2026-12-15: CI, Maven download retry (branch `ci/retry-maven-download`). Two runs of the API and API contract
  checks failed once and passed on a re-run. The one log I could read says `wget: Failed to fetch
  .../apache-maven-3.10.3-bin.zip`: the Maven wrapper downloads Maven itself and does not retry. Both workflows
  (`api.yml`, `api-contract.yml`) have a step "Download Maven" that runs `./mvnw --version` up to 3 times (pauses of
  10 and 20 s), and an `actions/cache` for `~/.m2/wrapper` (`setup-java` with `cache: maven` caches only
  `~/.m2/repository`). Decision to review: the build and the tests are not retried, so a flaky or failing test
  still shows. Maven's own dependency downloads retry 3 times by default and are unchanged. Tested here with the
  loop only (flaky, always failing and the real wrapper); the workflows themselves can run only on GitHub.
- 2026-12-16: Precision golden lines (branch `feature/relevance-precision`). `GoldenQueryTests` has a new expectation,
  `names: a;b` (at least 90% of the top names hold every word), and expectations can be joined with `|`. 20 lines check
  that the typed attribute is in the names (material, position, size, type, brand): all pass, 24 of 24 in the top
  results. 48 lines check names of two or three words in all 12 groups: 46 pass. Two known failures: "oil pan
  gasket" (0 results: two words are in no part and the retry lets only one miss) and "brake pad hardware" (the 806
  brake pads: Brake Pads names all its words, the hardware kit lacks "kit"). 283 golden lines in all.
- 2026-12-16: Precision fix 1, the product word (branch `feature/relevance-precision`). `CategoryMatcher` also matches a
  category that holds the last word of the text and more than half of its own words (at least two matched):
  weight is 4 per matched word plus the head bonus 4. "brake pad hardware" now gives Brake Hardware Kits (it
  lacked "kit") and not the 806 pads, whose full name matched but is only a modifier of the product "hardware".
  Side effect to know: "brake pad kit" gives the hardware kits too. Two unit tests; one known mark removed.
  451 API tests pass.
- 2026-12-16: Precision fix 2, the product alone (branch `feature/relevance-precision`). `PartSearcher.search` has a
  third step: with three words or more, and nothing found even with one word allowed to miss, it searches the
  last word alone (`PartSearchQuery.withText`; the category boosts are dropped, they belong to the old text).
  "oil pan gasket" and "valve cover gasket" give Gaskets and Seals (before, 0 results). Side effect to know: unknown
  words before a product are ignored, so "xxyy zzqq blade" shows blades. The response does not say so (same
  backlog item as the first retry). One unit test and one golden line added; both known marks removed.
  453 API tests pass.
- 2026-12-16: README (branch `docs/readme-examples-decisions`). The root README was out of date: "Sample queries" said "Not
  written yet", "Relevance before features" said "planned", and "do not use mocks" was overstated. Now: a table of
  sample queries (each one run through the frontend proxy on the rebuilt stack: same top categories as written),
  "How relevance is checked" (the golden queries and their command), and "Key technical decisions" in four groups
  (Search, Architecture, Quality, Left out on purpose) with the cost of each. The hybrid and vector search bullet
  is the text the user approved, plus the user's reason: an unpaid proof of concept with limited time and money (the
  free route is about a week of work; Elasticsearch's built-in models and RRF retriever need a paid license or a
  trial, per Elastic's docs and forum, to be re-checked before relying on it). "Known limits" in the README repeats three open items of `BACKLOG.md`, and
  the README links to it. Also fixed here: the Frontend UI row said highlights use
  `v-html` (PR #10 replaced it).
- 2026-12-16: BACKLOG.md is in the repository now (branch `docs/readme-examples-decisions`). It was a local file; it is rewritten for
  readers: finished items moved to "Done" with their PR numbers, the answered README plan removed, the 400-errors item
  narrowed to "more than 20 filter values", and an interview item and a hybrid-search idea added.
- 2026-12-17: A relaxed search is marked (branch `feature/relaxed-search-notice`). `PartSearchResult`, `SearchPage` and
  `SearchResponse` get an optional `relaxation` (`kind` ONE_WORD_MAY_MISS or PRODUCT_WORD_ONLY, and `searchedText`).
  It is set in the retry ladder of `PartSearcher.search`, and left out when the search ran as typed or when even
  the retries found nothing (nothing to explain). The page shows a quiet line (`RelaxedNotice`, wording in
  `utils/relaxation.ts`), as text and with `role="status"`. Golden queries: a new `relaxed:` expectation, and a line
  without it must run as typed, so a change that relaxes more searches fails a test. Only 2 of the 283 lines
  needed the mark ("oil pan gasket", "valve cover gasket"); "brake pds" and "xxyy zzqq blade" were added. Found on
  the way: "spark plug set" never needed the retry (3 words need 75% to match), so the README row and a code
  comment that used it as the example were wrong; both are fixed. 460 API tests, 80 frontend unit tests and 33
  browser tests pass.
- 2026-12-17: Test refinement, tier one (branch `test/tier-one-refinement`). (1) The filter cap is 50, not 20: the facets
  list up to 50 values (`PartSearcher.FACET_SIZE`), so with a cap of 20 a shopper could tick a 21st box and get a 400.
  A test ties the two numbers. This replaces the unguarded case that the 2026-12-15 entry left open. (2) The frontend
  test fakes are built by typed builders in `tests/helpers/api.ts`, from the generated types. Checked by breaking a
  builder on purpose: `npm run typecheck` failed with TS2353. (3) New unit tests for `useSearch` and `useSearchUrl`
  (the Nuxt functions are stubbed with `vi.stubGlobal`). Checked by mutation: removing the page reset and the abort
  signal each fails a test. (4) `./test-all.sh` runs the frontend checks, the API tests and the browser tests (it starts
  and stops the system, and finds a Chromium on the machine without downloading one). One run passed: 88 unit tests,
  461 API tests, 33 browser tests.
- 2026-12-18: Documentation of the structure (branch `docs/architecture-and-layout`). Audit: the architecture was described in
  four places, each partly, with no overview and no map of the code. New `docs/architecture.md`: the parts and ports
  (with a diagram), who owns which data, the flows through the real classes (search, type-ahead, index build), the
  contract chain, errors, the layers and a "where to look" table. Stale text fixed: the DataSources README said "no
  schema, seed data or index yet"; the API README had a "Planned tasks" list of finished work; `AGENTS.md` named
  `feature/search-poc` as the current branch, listed done steps as open and omitted `api-contract.yml`; the
  frontend docs said `useSearch` and `useSearchUrl` had only browser tests. Missing text added: the root README layout
  table (docs, compose, requirements, CI), the API package table (`CategoryMatcher`, `IndexService`, `SynonymRules`,
  `CategoryRepository` and more), a frontend folder table. Finding: no test enforces the API package rules (the
  frontend rules are lint rules); they are kept by review.

