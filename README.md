# Enterprise Retail Search POC

A proof-of-concept product search over a synthetic catalog of 50,000 unique SKUs
(auto parts). See [Requirements.md](Requirements.md) for the exercise requirements.

> Status: design settled and the API project is initialized (builds and its context
> test passes). No search features, data or front end yet. Architecture and decisions
> below describe the plan. Sections marked _TODO_ are filled in as the project is built.

All data is synthetic. No real company data, names or part numbers are used.

## Repository layout

| Directory | Contents |
|---|---|
| [Frontend](Frontend) | Vue 3 / Nuxt 3.21 single-page app |
| [API](API) | Spring Boot 4.2 REST API (Java 21, Maven) |
| [DataSources/Postgres](DataSources/Postgres) | Schema migrations and seed data |
| [DataSources/Elasticsearch](DataSources/Elasticsearch) | Index settings, mappings and synonyms |

## Setup instructions

_TODO: filled in once the Compose stack exists._ The goal is that Docker is the only
prerequisite and one command starts everything from a clean clone.

```bash
# Planned shape:
# docker compose up
```

- Prerequisites: Docker and Docker Compose. Building the API outside Docker also needs
  JDK 21 (the Maven wrapper downloads Maven itself).
- Start everything: `./run.sh` starts each local data store, the API and the front end
  as containers, and waits until each is healthy. The first run builds the two images and
  takes a few minutes. Then open http://localhost:3000. Stop with `./stop.sh`; add
  `--volumes` to delete local data. Both accept `--config FILE`.
- Development with watch: `./run.sh --dev` starts only the data stores, then run the apps
  yourself (see below).
- Start the data stores (each waits until healthy; a store in `remote` mode is skipped):

  ```bash
  ./DataSources/Postgres/start.sh
  ./DataSources/Elasticsearch/start.sh
  ```

  Stop them with the matching `stop.sh` (add `--volumes` to delete the data).
- Run the API locally with watch, against whichever stores the config file names:
  `API/dev.sh` (see [API](API/README.md)). Health: `curl localhost:8080/actuator/health`.
- Run the front end locally with hot reload: `Frontend/dev.sh` (see
  [Frontend](Frontend/README.md)), then open http://localhost:3000. It proxies `/api` to
  the API, so start the API first.
- Docker credential errors on pull (WSL with a missing `docker-credential-desktop`
  helper): remove the `credsStore` entry from `~/.docker/config.json`, or run with a
  `DOCKER_CONFIG` directory that has none. Public images need no login.
- Seed data: loaded automatically from committed data files on first start
- Run the API tests (needs JDK 21 and a Docker daemon your user can reach; the first run
  pulls Elasticsearch and Postgres images and takes a few minutes):

  ```bash
  cd API
  JAVA_HOME=/path/to/jdk-21 ./mvnw verify
  ```
- Configuration: environment variables read from a config file, `config/local.env` by
  default (all data stores as local containers, working defaults). To use remote data
  stores, copy `config/remote.env.example` to `config/remote.env`, fill it in, and set
  `CONFIG_FILE=config/remote.env`. Each store has its own `*_MODE` (`local` or `remote`),
  so they can be mixed. `config/remote.env` is git-ignored; never commit credentials.
- Troubleshooting: Elasticsearch on Linux and WSL2 needs `vm.max_map_count` of at
  least 262144: `sudo sysctl -w vm.max_map_count=262144`. (Not needed on the
  development machine, where it is already 1048576.)

## Architecture

| Tier | Technology | Responsibility |
|---|---|---|
| Front end | Vue 3 with Nuxt (SPA mode) | Search UI, results, filters, vehicle selector |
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
