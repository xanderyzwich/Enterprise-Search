# AGENTS.md

Working agreements and running notes for this repository. Humans and coding agents
should read this before making changes, and update it when a decision is made.

- Requirements (source of truth): [Requirements.md](Requirements.md)
- Original exercise document: kept locally, not in the repository (see `Requirements.md`)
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

- The root README is for interviewers. Keep it short. It has the four things the exercise asks for (setup,
  architecture, sample queries, key decisions). Anything else goes on a page in `docs/`.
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
| Documentation site | `site/` builds the repository's markdown into `/docs/` pages with 11ty and Tailwind. nginx in the frontend image serves them; the header has a plain **Docs** link | The app is never published, so no hosting, sitemap or search-engine work. The pages are not tested: they are not part of the product. `AGENTS.md` is a page too (`/docs/AGENTS/`), because the use of an agent is part of the story. The changelog file stays plain and append-only; the site shows it newest first |
| Priority | Relevance over feature count | Build an evaluation query set with expected top results |
| Stretch | Hybrid or vector search | Only after lexical search is measured |

## Repository layout

- `Frontend/` Vue 3 / Nuxt app: `scripts/` (`dev.sh`, `start.sh`, `stop.sh`), Dockerfile, compose file
- `API/` Spring Boot app: `docs/code-structure.md` (the package rules), `scripts/` (`dev.sh`, `start.sh`, `stop.sh`, `seed.sh`, `jdk.sh`, `generate-openapi.sh`), Dockerfile, compose file
- `DataSources/Postgres/` container scripts, compose file, `setup.sh` (container, schema and catalog with progress), `migrate.sh`, `migrations/`, `load.sh` and `seed/` (generated catalog)
- `DataSources/progress.sh` spinner and progress bar helpers for scripts
- `DataSources/Elasticsearch/` container scripts and compose file. The index itself (mapping,
  analyzers, synonyms) lives in `API/src/main/resources/search/`, because the API builds it
- `docs/` the architecture overview (`architecture.md`), the key decisions (`decisions.md`), the data rules
  (`data-rules.md`), testing (`testing.md`) and CI (`ci.md`)
- `site/` the documentation site: 11ty and Tailwind build the markdown files into the `/docs/` pages (see its README)
- `Requirements.md` the requirements (with working notes). The original exercise document is not in the repository
- `.github/workflows/` CI (`api.yml`, `api-contract.yml`, `frontend.yml`), and `.githooks/pre-commit`, which keeps the OpenAPI file and the frontend types in step
- `CHANGELOG.md` the log of notable changes and decisions, newest last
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
   hybrid or vector search. (Both were dropped, and there is no Google Cloud sketch: see "Open questions".)

## Out of scope (observability)

Prometheus, Grafana, ELK, alerting, distributed tracing and Spring Boot Admin. Each adds
containers or memory and breaks "Docker is the only prerequisite, one command starts
everything". `/actuator/prometheus` already shows how to connect them.

## Open questions

None. They were answered on 2026-12-15:

- **Live or beforehand?** The system is built beforehand and demonstrated.
- **Where is the demo?** On the owner's machine (`./run.sh`). There is no cloud deployment, and none is planned.
- **Is hybrid or vector search in scope?** No. It is left out on purpose (see [docs/decisions.md](docs/decisions.md)).

## Log

The log of notable changes and decisions is in [CHANGELOG.md](CHANGELOG.md). Add one line to it for each notable
change or decision, newest last, with the next version and the date (the header of the file has the rule), in the same commit as the change. The table "Decisions so far" above stays here.
