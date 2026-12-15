# Enterprise Retail Search POC

A product search proof of concept for 50,000 auto-part SKUs. All data is synthetic.
The exercise text is in [Requirements.md](Requirements.md).

**Status:** The set-up, the catalog data, the search index and the search screen are complete.
One command starts the system, creates the schema, loads 50,000 synthetic SKUs and builds the
index. Search has filters, a vehicle filter, type-ahead and aliases for old names. A fixed list of
searches measures the relevance. Open http://localhost:3000, or use the API alone:
`curl 'localhost:3000/api/search?q=brake+pads'`.

These documents are also a small website. The **Docs** link in the header of the app opens it
(http://localhost:3000/docs/). See [Documentation site](#documentation-site).

## Setup instructions

Prerequisite: Docker with Compose.

```bash
./run.sh
```

This command builds and starts PostgreSQL, Elasticsearch, the API and the frontend.
The first start builds two images and takes a few minutes. Then open
http://localhost:3000.

To stop the system, run `./stop.sh`. Add `--volumes` to delete the local data.

More run options are in the project READMEs:

- [API](API/README.md): watch mode, tests, container
- [Frontend](Frontend/README.md): hot reload, lint
- [Data stores](DataSources/README.md): run one store, reset a store
- [Configuration](config/README.md): remote PostgreSQL or Elasticsearch, ports

If the start fails:

- Docker reports `permission denied`: add your user to the `docker` group. Log in again.
- Elasticsearch stops at start-up on Linux: run `sudo sysctl -w vm.max_map_count=262144`.

## Architecture

| Component | Technology | Task |
|---|---|---|
| Frontend | Vue 3, Nuxt 3.21 (SPA mode) | Search screen |
| API | Spring Boot 4.2, Java 21, JPA/Hibernate | Receives search requests, queries the index, reads the records |
| Search index | Elasticsearch 9.3 | Full-text search, facets, suggestions, highlights |
| Database | PostgreSQL 17 | Source data for SKUs, categories, vehicles and fitment |

Request flow:

1. The frontend sends a search request to the API.
2. The API queries Elasticsearch. Elasticsearch returns ranked SKU ids, facet counts and highlights.
3. The API reads the full records for these ids from PostgreSQL in one query.
4. The API returns the result to the frontend.

The frontend never contacts Elasticsearch.

[docs/architecture.md](docs/architecture.md) has the diagram, the flows through the code (search, type-ahead,
index build), who owns which data, and a map of where to look.

## Sample queries

Type these in the search box at http://localhost:3000, or send them to the API:

```bash
curl 'localhost:3000/api/search?q=windshield+wiper'
curl 'localhost:3000/api/search?q=brake+pads&make=Honda&model=Civic&year=2015'
```

| Query | What it shows | Best results |
|---|---|---|
| `windshield wiper` | An old name finds the catalog's name. Typing `windshield` alone completes to Wiper Blades. | Wiper Blades |
| `cam belt`, `generator` | Aliases: names a customer may say. | Timing Belts, Alternators |
| `synthetic oil` | The category named by the words ranks first. | Synthetic Oil |
| `oil filter`, `synthetic oil filter`, `engine oil filter` | The last word is the product, so these are filters. | Oil Filters |
| `brake pad hardware` | Hardware for pads, not the pads. | Brake Hardware Kits |
| `oil pan gasket` | No part has "oil" and "pan". The search looks for the product, and a note says so. | Gaskets and Seals |
| `brake pds` | A misspelled word. A part may lack one word, and a note says so. | Brake parts |
| `spark plug set` | Three words: most of them must match, so "set" does not hide the plugs. | Spark Plugs |
| `suspension` | A department name finds the parts in it. | Suspension parts (Bushings, Sway Bar Links first) |
| `TOY-IS-17919` | A part number is an exact match. | One part |
| `brake pads` for a 2015 Honda Civic | A vehicle is a filter: the part fits it or is universal. | 25 parts |

### How relevance is checked

`GoldenQueryTests` runs the searches of a shopper on the real catalog: the committed 50,000 parts and the
real index. Each line of [`golden-queries.tsv`](API/src/test/resources/golden-queries.tsv) is one search with
the expected answer: a category, words in the names, a part number or a range of totals. The lines cover part
types, material and position words, part numbers, brands, vehicles and every alias.

```bash
cd API && ./mvnw test -Dtest=GoldenQueryTests
```

The test needs Docker and JDK 21, and takes about one minute. A line can be marked as a known failure.
It must keep failing, and when a change makes it pass, the test says so. This way a fix cannot go unnoticed.
Each ranking change since the first golden lines came with new lines first, marked as known failures.

## Key technical decisions

Each decision has the reason and what it costs. The full table is in [AGENTS.md](AGENTS.md), and the rules of
the synthetic data are in [docs/data-rules.md](docs/data-rules.md).

### Search

- **Relevance before features.** The exercise rates relevance above the number of features. Every ranking
  change is checked against the golden queries above.
- **A vehicle is a filter, not a score.** A part fits the chosen vehicle or is universal. Fitment is a `nested`
  field, so make, model and year match on one vehicle. Cost: a near fit never shows.
- **Aliases are one plain file.** [`synonyms.txt`](API/src/main/resources/search/synonyms.txt) holds the names
  a counter rep may hear ("windshield", "cam belt", "generator"). Search and type-ahead read the same file, so
  they cannot disagree. A rule goes one way, from the said name to the catalog name. Cost: a change needs an
  index rebuild, and misspellings are not covered.
- **The more specific name wins.** A category named by the typed words gets a boost, and the last word is the
  product ("oil filter" is a filter, not oil). It is a boost, never a filter, so a wrong guess hides nothing.
- **A search that finds nothing tries again.** First with one word allowed to miss, then with the product word
  alone. The response says which retry gave the results, and the page shows a quiet line. Cost: the shopper may
  not notice it.
- **Facets use a post filter.** Each facet leaves out its own filter, so the shopper still sees the other values.
  Paging stops at 10,000 results (the Elasticsearch window), and the screen stops there too.

### Architecture

- **Elasticsearch and PostgreSQL together.** PostgreSQL holds the source data. Elasticsearch holds a derived
  index that the team can rebuild at any time. Elasticsearch has no multi-document transactions, and a mapping
  change needs a reindex.
- **The index returns ids. PostgreSQL returns the details.** Price and stock are always current, and the index
  never holds them. Cost: one extra query for each page.
- **Versioned indices behind an alias.** The API builds a new index and then moves the alias, so the old index
  serves until the new one is ready. A failed build leaves the alias alone.
- **A store that cannot answer gives 503.** The body is a problem detail with `Retry-After`. Other Elasticsearch
  errors stay 500, so a bug is not hidden. The liveness check asks no store, so an outage does not restart
  healthy instances.
- **The API contract is code-first.** The OpenAPI file and the frontend types are generated and committed. A
  pre-commit hook regenerates them, and CI fails when they are stale.
- **Layers, and calls go down only.** The API packages follow the roles (controller, service, stores), and the
  frontend has lint rules for its layers (pages, composables, API client, utils).
- **The URL holds the search state.** A refresh or a shared link shows the same search. The screen uses native
  HTML first. Part text is never inserted as HTML: the highlight is built from text and `<mark>` elements.
- **One configuration file, and the browser calls only `/api`.** Each store runs locally in a container or
  remotely. A proxy sends the browser's call to the API, so the build holds no API address and there is no CORS.

### Quality

- **Real databases in most tests.** The API tests use Testcontainers with PostgreSQL and Elasticsearch. A few
  tests use mocks where the layer itself is the subject, such as the OpenAPI test and the frontend composables.
- **Fixed synthetic data.** A seeded generator makes 50,000 SKUs in groups of one OEM part and its aftermarket
  alternatives, with fitment and stock. The output is committed, so every run uses the same data, and a
  validation test checks the rules.
- **Browser tests run against the whole system.** Playwright checks the search screen end to end. CI runs the
  API tests, the contract checks and the frontend lint, type check and unit tests. It does not start the
  whole system, so the browser tests run locally. `./test-all.sh` runs everything, including them. The fake API
  answers in the frontend tests are built from the generated API types, so a contract change breaks them at
  compile time.

### Left out on purpose

- **Lexical search, with hybrid and vector search left out.** Relevance was measured before any optional
  feature was added. The measured gaps (misspellings, general one-word searches, ties between categories) are
  not ones that embeddings fix. The names are short and structured, so keyword search with a maintained alias
  file already ranks them well. An embedding model would add infrastructure that breaks the one-command start.
  Part numbers must stay an exact match in any case. This is an unpaid proof of concept with limited time.
  Elasticsearch's built-in models need a paid license or a trial, and its fusion feature is reported to need
  one too. The free route (a small model that we run, and our own code to fuse the two rankings) is about a
  week of work. The path to hybrid search is open: keep lexical as the base, add a vector field, fuse the two
  rankings, and use the golden queries to check it.
- **No observability stack.** Prometheus, Grafana, tracing and alerting each add containers and break "Docker
  is the only prerequisite". The API exposes Prometheus metrics on a separate management port, so connecting
  one is a small step.
- **No cart, checkout or cloud deployment.** The exercise puts the first two out of scope and the third is
  optional. The configuration already supports remote data stores.
- **Known limits.** Misspellings need fuzzy matching. A one-word search such as "brake" does not choose
  between categories, because no popularity data exists. These and the next work are in [BACKLOG.md](BACKLOG.md).

## Tests

```bash
./test-all.sh
```

It runs, in order: the frontend lint, type check and unit tests; all API tests (Docker must run, because
Testcontainers starts its own databases); then it starts the system, runs the browser tests and stops it. It
stops at the first failure and prints a summary. `--skip-api`, `--skip-e2e` and `--keep-running` change what it
does (`--help` lists them). It needs JDK 21, `npm ci` done in `Frontend/`, and a Chromium for the browser tests.
Each part also runs alone: see [API/README.md](API/README.md) and [Frontend/README.md](Frontend/README.md).

## Git hooks

Turn on the repository hooks once per clone:

```bash
git config core.hooksPath .githooks
```

The pre-commit hook runs when a commit touches the API code or the generated API files. It
regenerates `API/openapi.json` and `Frontend/types/api.generated.ts` and adds them to the same
commit. If nothing changed, it does nothing. If the description cannot be built, the commit is
blocked. Run the same steps by hand with `./sync-api-types.sh`.

CI checks both files in the workflow `API contract`, as two separate checks: "OpenAPI description is up
to date" and "Frontend types are up to date". Make both required in the branch protection of `main`.
The workflow has no path filter, so the checks report on every pull request.

## Documentation site

The markdown files of this repository are also published as web pages at `/docs/` of the frontend,
with a side list, the diagram of the architecture, and the changelog newest first. The pages are
built from the files, so there is nothing to keep in step. The build is in [site](site), and the
frontend image runs it (nginx serves the result). `site/eleventy.config.js` lists the pages.

To edit the site with reload, run it on its own port (the app is not served there):

```bash
cd site && npm install && npm run serve   # http://localhost:3001/docs/
```

A link to a file that is not a page (code, scripts, config) goes to the file on GitHub. The site has no tests
on purpose: it is not part of the product.

## How this was built

This project was built with an AI coding agent (Claude Code), which the exercise allows. The owner set the
working agreements, reviewed every change, and made every push and pull request.
[AGENTS.md](AGENTS.md) holds the agreements and every decision. [CHANGELOG.md](CHANGELOG.md) records each
change, why it was made, and how it was checked. Commits made by the agent carry a co-author line.

## Repository layout

| Path | Contents |
|---|---|
| [Frontend](Frontend) | Nuxt single-page app |
| [API](API) | Spring Boot API |
| [DataSources](DataSources) | PostgreSQL and Elasticsearch containers |
| [config](config) | Configuration files for all components |
| [docs](docs) | The architecture overview and the data rules |
| [site](site) | The documentation site: builds these markdown files into the `/docs/` pages |
| `run.sh`, `stop.sh` | Start and stop the system |
| `test-all.sh` | Run every test: frontend, API and browser |
| `sync-api-types.sh` | Rebuild the OpenAPI file and the frontend types |
| `compose.yaml` | Joins the compose files of the four components |
| [Requirements.md](Requirements.md) | The exercise requirements, with working notes |
| [AGENTS.md](AGENTS.md) | Working agreements and every decision |
| [CHANGELOG.md](CHANGELOG.md) | What changed and why, one entry for each notable change |
| [BACKLOG.md](BACKLOG.md) | Upcoming work |
| [.githooks](.githooks) | The pre-commit hook |
| [.github/workflows](.github/workflows) | CI: the API tests, the API contract check and the frontend checks |
