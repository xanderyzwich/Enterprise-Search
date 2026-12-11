# Enterprise Retail Search POC

A proof-of-concept product search over a synthetic catalog of 50,000 unique SKUs
(auto parts). See [Requirements.md](Requirements.md) for the exercise requirements.

> Status: project boilerplate is complete. The stack starts from a clean clone with one
> command (all four components healthy, API health shows Postgres and Elasticsearch up).
> There is no schema, seed data, search endpoint or search UI yet. Architecture and
> decisions below describe the plan. Sections marked _TODO_ are filled in as the project
> is built.

All data is synthetic. No real company data, names or part numbers are used.

## Repository layout

| Path | Contents |
|---|---|
| [Frontend](Frontend) | Vue 3 / Nuxt 3.21 single-page app |
| [API](API) | Spring Boot 4.2 REST API (Java 21, Maven) |
| [DataSources/Postgres](DataSources/Postgres) | Postgres container, later schema migrations and seed data |
| [DataSources/Elasticsearch](DataSources/Elasticsearch) | Elasticsearch container, later index settings and mappings |
| [config](config) | Configuration files shared by the scripts and the API |
| `run.sh`, `stop.sh` | Start and stop everything |
| `compose.yaml` | Includes each component's own compose file |

Each component directory has its own `start.sh` and `stop.sh` (as deployed, in
containers), and the API and front end also have `dev.sh` (local, with watch).

## Setup instructions

Prerequisite: Docker with Compose. Nothing else is needed to run the system.

```bash
./run.sh        # starts Postgres, Elasticsearch, the API and the front end; waits until healthy
```

Then open http://localhost:3000. The first run builds two images and takes a few minutes.
Stop everything with `./stop.sh`; add `--volumes` to also delete the local data.

By default every component runs locally in containers, using the settings in
[config/local.env](config/local.env).

### More options

Each project's README covers its own ways to run:

| To do this | See |
|---|---|
| Develop the API with watch, run its tests, run it as a container | [API/README.md](API/README.md) |
| Develop the front end with hot reload, lint it | [Frontend/README.md](Frontend/README.md) |
| Run or reset a single data store | [DataSources/README.md](DataSources/README.md) |
| Use remote Postgres or Elasticsearch, change ports or credentials | [config/README.md](config/README.md) |

### Troubleshooting

- **`permission denied` on the Docker socket:** add your user to the `docker` group
  (`sudo usermod -aG docker $USER`) and log in again.
- **`docker pull` fails with `docker-credential-desktop` not found (WSL):** if
  `~/.docker/config.json` contains only `{"credsStore": "desktop"}`, delete it.
- **Elasticsearch exits at startup, or a port is already in use:** see
  [DataSources/Elasticsearch](DataSources/Elasticsearch/README.md) and
  [config/README.md](config/README.md).

## Architecture

| Tier | Technology | Responsibility |
|---|---|---|
| Front end | Vue 3 with Nuxt 3.21 (SPA mode) | Search UI, results, filters, vehicle selector |
| Middleware | Spring Boot 4.2 REST API, Java 21 (JPA/Hibernate) | Accepts search requests, queries the index, hydrates results from the database |
| Search index | Elasticsearch | Full-text search, facets, suggestions, highlighting |
| Database | PostgreSQL | System of record for SKUs, categories, vehicles and fitment |

Request flow (planned):

1. The SPA sends a search request (text, filters, selected vehicle, sort, page) to the API.
2. The API builds an Elasticsearch query and receives ranked SKU ids, facet counts and
   highlights.
3. The API loads the full records for that page of ids from PostgreSQL in one batched
   query, keeps the search order, and skips any id no longer in the database.
4. The API returns the combined result to the SPA.

The SPA never talks to Elasticsearch directly.

## Sample queries

_TODO: queries that demonstrate relevance, with what each should show._

| Query | What it demonstrates | Expected top result |
|---|---|---|
| _TODO_ | _TODO_ | _TODO_ |

## Key technical decisions

- **Elasticsearch plus PostgreSQL, not Elasticsearch alone.** The index is derived data
  and can be rebuilt from the database. Elasticsearch is not designed as a system of
  record: no multi-document transactions, eventual consistency, and mapping changes
  require a reindex. Keeping PostgreSQL as the source of truth also gives a natural
  place for JPA/Hibernate.
- **Search returns ids; the database supplies detail.** Price-like and frequently
  changing fields stay fresh, and the index holds only what search, facets and the
  result list need. Cost: one extra batched query per page, and the index can lag the
  database slightly.
- **Versioned indices behind an alias.** A new index is built and the alias is swapped,
  so rebuilding the index causes no downtime. The same indexer is used for seeding and
  for reindexing.
- **Real PostgreSQL in Docker Compose** rather than an embedded database, so the
  dialect matches what a production deployment would use. Schema is managed with Flyway.
- **Official Elasticsearch Java client** (via Spring Boot's Elasticsearch starter) rather
  than Spring Data Elasticsearch, for explicit control over the query DSL during
  relevance tuning.
- **Spring Boot 4.2 on Java 21 with Maven.** Current Boot release on a long-term-support
  JDK; the Maven wrapper means no local Maven install is needed. Tests use Testcontainers
  against real Elasticsearch and Postgres, not mocks.
- **Nuxt in SPA mode.** Familiar tooling, built on Vite, and the exercise allows any
  modern framework.
- **Fitment as vehicle ids.** Each SKU stores the vehicle configurations it fits.
  Storing year, make and model as separate arrays would lose the pairing and produce
  false matches. A fixed vehicle set is used, and fitment follows vehicle generations.
- **Hierarchical categories.** Each SKU stores its full category path so facets can
  drill down level by level.
- **Seed data is generated once and committed.** The generator lives in this repository
  and is deterministic (fixed seed, no random ids or timestamps). Its output is
  committed as gzipped data files, and a test checks that regenerating produces the same
  data. A clean clone loads the files instead of generating them.
- **Relevance over feature count.** The exercise weights relevance, architecture and
  reasoning above the number of features. A small query set with expected top results
  will be used to measure ranking.

## Trade-offs and what was cut

_TODO_

## Search relevance evaluation

Planned: about 20 queries with the SKUs expected near the top (including a part number,
a misspelling and a vehicle-specific query), run by a script that reports the rank of
each expected result. _TODO: results._

## Moving to Google Cloud (optional)

_TODO_
