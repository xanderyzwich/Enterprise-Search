# API

Spring Boot REST API with JPA/Hibernate.

Planned tasks:

- Done: build the search index from PostgreSQL (see Search index below).
- Provide these endpoints: search, single SKU, facet counts, suggestions, health.
- Build Elasticsearch queries. Map the responses to DTOs.
- Read the full SKU records from PostgreSQL in one query for each result page.
  Keep the search order. Skip missing records.
- Write structured logs and metrics. Read the configuration from environment variables.

The API uses the data stores in [DataSources](../DataSources/README.md).

## Build

Spring Initializr generated the project:

- Spring Boot 4.2.0, Java 21, Maven (wrapper included)
- Package `com.example.partsearch`

Dependencies:

- Web (MVC), Validation, Spring Data JPA, PostgreSQL driver
- Flyway, for tests only. The tests apply the migration files to a test database. The
  API never migrates the database. See [DataSources/Postgres](../DataSources/Postgres/README.md).
- Elasticsearch client starter. It brings the official `elasticsearch-java` client.
  The project does not use Spring Data Elasticsearch.
- Actuator and Micrometer Prometheus
- Testcontainers, for tests
- Spring Boot DevTools. It restarts the app when compiled classes change. The packaged
  jar does not include it.

Build and test the API. Java 21 is necessary. If Java 21 is not your default JDK, set
`JAVA_HOME` for the command:

```bash
JAVA_HOME=/path/to/jdk-21 ./mvnw verify
```

The tests use Testcontainers. Your user must have access to the Docker daemon.

## Seed data

`API/seed.sh` generates the synthetic catalog (50,000 SKUs by default) as gzipped CSV files in
`DataSources/Postgres/seed`. It needs only JDK 21. The input files and the method are in
[src/main/resources/seed](src/main/resources/seed/README.md). Postgres loads the files with
`DataSources/Postgres/load.sh`.

## Configuration

The API reads these environment variables. The defaults match `config/local.env`:

- `POSTGRES_HOST`, `POSTGRES_PORT`, `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD`,
  `POSTGRES_SSLMODE`
- `ELASTICSEARCH_URI`, `ELASTICSEARCH_API_KEY`
- `API_MANAGEMENT_PORT`

The file `src/main/resources/application.properties` maps them. The API does not run
database migrations. Run `DataSources/Postgres/migrate.sh` (`./run.sh` does it for a local
database).

## Run locally with watch

Start the local data stores from the repository root. Skip this step for remote stores.
Then start the API:

```bash
./run.sh --dev
API/dev.sh              # watch mode
API/dev.sh --no-watch   # your IDE does the building
```

`dev.sh` does these tasks:

- It reads the config file (`CONFIG_FILE`, default `config/local.env`).
- It finds a JDK 21 or newer. It does not change your default Java.
- It runs the API on port 8080 (`API_PORT`).
- DevTools restarts the app when compiled classes change.
- A loop recompiles the project when a source file changes.

To check the API, run `curl localhost:8080/readyz`. The response shows the status of
PostgreSQL and Elasticsearch.

## Health and monitoring

The API uses Spring Boot Actuator. It serves two ports.

| Port | Path | Purpose |
|---|---|---|
| 8080 (`API_PORT`) | `/livez` | Liveness: the process works. It checks no data store. |
| 8080 (`API_PORT`) | `/readyz` | Readiness: the API can serve requests. It checks PostgreSQL and Elasticsearch. |
| 8081 (`API_MANAGEMENT_PORT`) | `/actuator/health` | All health components |
| 8081 (`API_MANAGEMENT_PORT`) | `/actuator/info` | Build name, version and time |
| 8081 (`API_MANAGEMENT_PORT`) | `/actuator/metrics` | JVM, HTTP and connection pool metrics |
| 8081 (`API_MANAGEMENT_PORT`) | `/actuator/prometheus` | The same metrics in Prometheus format |

- Liveness must not depend on a data store. If it did, a database outage would make an
  orchestrator restart all healthy API instances.
- The frontend proxy sends only `/api/...` to port 8080. The management port is not
  reachable from the browser. Both ports bind to localhost.
- Other Actuator endpoints (`env`, `heapdump`, `shutdown`) are not exposed.
- The build time in `/actuator/info` shows 1980-02-01. The Initializr pom sets a fixed
  timestamp for reproducible builds.

## Run as a container

```bash
API/start.sh   # builds the image, starts the container, waits until healthy
API/stop.sh
```

The [Dockerfile](Dockerfile) builds the jar with Maven in a JDK 21 image. It runs the jar
in a JRE 21 image as a non-root user. The image build does not run the tests, because
they need Docker. Run `./mvnw verify` separately.

`start.sh` connects to a local store by its Compose service name. It connects to a remote
store at the host in the config file. Any mix of local and remote stores works. The
container listens on `API_PORT` (default 8080) and `API_MANAGEMENT_PORT` (default 8081),
on localhost only. Its health check calls `/readyz`.

## Code layout

Packages are layers. Each layer has its own types, and the service maps between them.

| Package | Job | Types |
|---|---|---|
| `controller` | HTTP only: parse the request, call a service, return a response | request and response records |
| `service` | Business logic | business types such as `Part` |
| `postgres` | Reads Postgres (JPA, read only) | `SkuEntity` and friends, `SkuRepository` |
| `elasticsearch` | Builds and queries the index | `PartDocument`, `PartIndex`, `IndexDefinition` |
| `seed` | The seed data generator (a tool) | |

Calls go down: `controller`, then `service`, then `postgres` or `elasticsearch`. A store
package never imports a service. There is no `controller` package yet. It comes with the
search endpoint.

## Search index

`IndexService` builds the index from Postgres. It reads SKUs in batches of 1,000. Brand,
category and fitment load in batches, not one by one. It maps each SKU to a `Part`, then to
a `PartDocument`, and writes them to a new versioned index. Then it moves the alias `parts`. The design is in [DataSources/Elasticsearch](../DataSources/Elasticsearch/README.md).

`search.index.on-startup` (environment variable `SEARCH_INDEX_ON_STARTUP`) controls the build
at startup: `if-missing` (default), `always` or `never`. If the build fails, the API logs the
error and keeps running.

Status: the API runs in watch mode and as a container, and it builds the search index.
It has no search endpoint yet.
