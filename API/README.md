# API

Spring Boot REST API with JPA/Hibernate.

Planned responsibilities:

- Endpoints: search, single SKU, facet counts, suggestions, health
- Builds Elasticsearch queries and maps responses to its own DTOs
- Loads full SKU records from Postgres in one batched query per result page,
  preserving search order and skipping missing rows
- Structured logs, metrics, and configuration through environment variables

Depends on the stores described in [../DataSources](../DataSources).

## Build

Generated with Spring Initializr: Spring Boot 4.2.0, Java 21, Maven (wrapper included),
package `com.example.partsearch`.

Dependencies: Web (MVC), Validation, Spring Data JPA, PostgreSQL driver, Flyway (switched off:
migrations are a separate step, and the starter will be removed once that step exists),
Elasticsearch client starter (brings the official `elasticsearch-java` client, not Spring
Data Elasticsearch), Actuator, Micrometer Prometheus, Testcontainers, and Spring Boot
DevTools (development only: restarts the app when compiled classes change; it is
excluded from the packaged jar).

Java 21 is required. If it is not your default JDK, point `JAVA_HOME` at it for the command:

```bash
JAVA_HOME=/path/to/jdk-21 ./mvnw verify
```

Tests use Testcontainers, so the Docker daemon must be reachable by your user.

## Configuration

The API reads its data store locations from environment variables, with defaults that
match `config/local.env`: `POSTGRES_HOST`, `POSTGRES_PORT`, `POSTGRES_DB`,
`POSTGRES_USER`, `POSTGRES_PASSWORD`, `POSTGRES_SSLMODE`, `ELASTICSEARCH_URI`,
`ELASTICSEARCH_API_KEY` (see `src/main/resources/application.properties`). The API does
not run database migrations; that is a separate step.

## Run locally with watch

Start the data stores first (`./run.sh` from the repository root, or skip it when using
remote stores), then:

```bash
API/dev.sh              # from the repository root
API/dev.sh --no-watch   # let your IDE do the building
```

`dev.sh` reads the config file (`CONFIG_FILE`, default `config/local.env`), finds a JDK 21+
without changing your default Java, and runs the API on port 8080. DevTools restarts the
app when compiled classes change, and a loop recompiles when a source file changes.
Check it with `curl localhost:8080/actuator/health`, which lists the status of Postgres
and Elasticsearch.

## Run as a container

```bash
API/start.sh   # builds the image, starts the container, waits until healthy
API/stop.sh
```

The [Dockerfile](Dockerfile) builds with Maven in a JDK 21 image and runs the jar on a
JRE 21 image as a non-root user. Tests are not run during the image build (they need
Docker); run `./mvnw verify` separately. `start.sh` reaches a local store by its Compose
service name and a remote store at the host or URI in the config file, so any mix works.
The container listens on `API_PORT` (default 8080), bound to localhost.

Status: scaffolded, configurable, runs in dev mode and as a container; no application
code yet.
