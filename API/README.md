# API

Spring Boot REST API with JPA/Hibernate.

Planned tasks:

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
- Flyway. It is switched off, because migrations are a separate step. Remove this
  starter when that step exists.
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

## Configuration

The API reads these environment variables. The defaults match `config/local.env`:

- `POSTGRES_HOST`, `POSTGRES_PORT`, `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD`,
  `POSTGRES_SSLMODE`
- `ELASTICSEARCH_URI`, `ELASTICSEARCH_API_KEY`

The file `src/main/resources/application.properties` maps them. The API does not run
database migrations.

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

To check the API, run `curl localhost:8080/actuator/health`. The response shows the
status of PostgreSQL and Elasticsearch.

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
container listens on `API_PORT` (default 8080), on localhost only.

Status: the API runs in watch mode and as a container. It has no application code yet.
