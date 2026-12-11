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

Dependencies: Web (MVC), Validation, Spring Data JPA, PostgreSQL driver, Flyway,
Elasticsearch client starter (brings the official `elasticsearch-java` client, not Spring
Data Elasticsearch), Actuator, Micrometer Prometheus, Testcontainers, and Spring Boot
DevTools (development only: restarts the app when compiled classes change; it is
excluded from the packaged jar).

Java 21 is required. If it is not your default JDK, point `JAVA_HOME` at it for the command:

```bash
JAVA_HOME=/path/to/jdk-21 ./mvnw verify
```

Tests use Testcontainers, so the Docker daemon must be reachable by your user.

Status: scaffolded, no application code yet.
