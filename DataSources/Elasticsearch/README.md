# Elasticsearch

Derived search index. Always rebuildable from Postgres.

## Running

```bash
./DataSources/Elasticsearch/start.sh            # from the repository root
curl localhost:9200
./DataSources/Elasticsearch/stop.sh             # keeps the data
./DataSources/Elasticsearch/stop.sh --volumes   # deletes the data volume
```

The scripts read `config/local.env` by default. Use another file with
`CONFIG_FILE=path/to/file`.

- **Local mode** (`ELASTICSEARCH_MODE=local`): `start.sh` runs the container from
  [compose.yaml](compose.yaml) and waits for its health check. The published port is
  taken from `ELASTICSEARCH_URI`.
- **Remote mode** (`ELASTICSEARCH_MODE=remote`): `start.sh` and `stop.sh` do nothing.
  The API and init scripts connect to `ELASTICSEARCH_URI`, with `ELASTICSEARCH_API_KEY`
  if one is set. A real remote cluster needs HTTPS and authentication.
- Image: `docker.elastic.co/elasticsearch/elasticsearch:9.3.3` (pinned; the API's
  Testcontainers tests use the same version).
- Single node, JVM heap capped at 512 MB (`ELASTICSEARCH_JAVA_OPTS` to change).
- The local container has security off, so its port is bound to `127.0.0.1` only.
- Data lives in the named volume `elasticsearch-data`.
- The health check waits for cluster status yellow (a single node cannot place replicas,
  so yellow is normal for indices with replicas).
- Container exits at startup on Linux or WSL2? Raise the kernel limit:
  `sudo sysctl -w vm.max_map_count=262144`.

## Planned contents

- Index settings and mappings (analyzers, edge-ngram for type-ahead, field types)
- Synonym files
- Versioned index and alias conventions, and a script that creates the index

Status: container scripts done; no index defined yet.
