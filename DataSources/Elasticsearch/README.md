# Elasticsearch

Derived search index. Always rebuildable from Postgres.

## Running

Defined in [compose.yaml](compose.yaml) and included by the root `compose.yaml`.
From the repository root:

```bash
docker compose up -d --wait elasticsearch
curl localhost:9200
```

- Image: `docker.elastic.co/elasticsearch/elasticsearch:9.3.3` (pinned; the API's
  Testcontainers tests use the same version)
- Single node, JVM heap capped at 512 MB (`ELASTICSEARCH_JAVA_OPTS` to change).
- Security is off for local development, so the port is bound to `127.0.0.1` only.
  Change the port with `ELASTICSEARCH_PORT`.
- Data lives in the named volume `elasticsearch-data`. Remove it with
  `docker compose down -v`.
- The health check waits for cluster status yellow (a single node cannot place replicas,
  so yellow is normal for indices with replicas).
- Container exits at startup on Linux or WSL2? Raise the kernel limit:
  `sudo sysctl -w vm.max_map_count=262144`.

## Planned contents

- Index settings and mappings (analyzers, edge-ngram for type-ahead, field types)
- Synonym files
- Versioned index and alias conventions

Status: container running; no index defined yet.
