# API

Spring Boot REST API with JPA/Hibernate.

Planned responsibilities:

- Endpoints: search, single SKU, facet counts, suggestions, health
- Builds Elasticsearch queries and maps responses to its own DTOs
- Loads full SKU records from Postgres in one batched query per result page,
  preserving search order and skipping missing rows
- Structured logs, metrics, and configuration through environment variables

Depends on the stores described in [../DataSources](../DataSources).

Status: not yet scaffolded.
