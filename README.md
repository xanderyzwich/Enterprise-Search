# Enterprise Retail Search POC

A product search proof of concept for 50,000 auto-part SKUs. All data is synthetic.
The exercise text is in [Requirements.md](Requirements.md).

**Status:** The project set-up, the catalog data and the search index are complete. One command
starts the system, creates the schema, loads 50,000 synthetic SKUs and builds the index. The
search screen works at http://localhost:3000 (the API alone: `curl 'localhost:3000/api/search?q=brake+pads'`).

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

## Sample queries

Not written yet. They come with the search endpoint.

Planned relevance test: about 20 queries, each with the expected top SKU. A script
reports the rank of each expected SKU.

## Key technical decisions

Decisions marked *planned* are not built yet.

- **Elasticsearch and PostgreSQL together.** PostgreSQL holds the source data.
  Elasticsearch holds a derived index that the team can rebuild at any time.
  Elasticsearch has no multi-document transactions, and a mapping change needs a reindex.
- **The index returns ids. PostgreSQL returns the details.** Stock and other changing
  fields stay current. The cost is one extra query for each page.
- **Versioned indices behind an alias.** The API builds a new index and then moves the alias, so
  the old index serves until the new one is ready. A failed build leaves the alias alone.
- **One configuration file for all components.** Each data store runs locally in a
  container or remotely. The file sets the mode for each store.
- **The browser calls only `/api`.** A proxy sends the call to the API. The build holds no
  API address, and there is no CORS set-up.
- **Real databases in tests.** The API tests use Testcontainers with Elasticsearch and
  PostgreSQL. They do not use mocks.
- **Fixed synthetic data.** A seeded generator makes the catalog: 50,000 SKUs in groups of one
  OEM part and its aftermarket alternatives, with vehicle fitment and stock. The output is
  committed, so every run uses the same data.
- **Relevance before features (planned).** The exercise rates search relevance above the number of
  features. The relevance test measures the ranking.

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

## Repository layout

| Path | Contents |
|---|---|
| [Frontend](Frontend) | Nuxt single-page app |
| [API](API) | Spring Boot API |
| [DataSources](DataSources) | PostgreSQL and Elasticsearch containers |
| [config](config) | Configuration files for all components |
| `run.sh`, `stop.sh` | Start and stop the system |
| `sync-api-types.sh` | Rebuild the OpenAPI file and the frontend types |
| [.githooks](.githooks) | The pre-commit hook |
