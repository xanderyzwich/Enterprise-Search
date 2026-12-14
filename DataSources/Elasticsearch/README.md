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
- The health check waits for cluster status yellow. A single node cannot place replicas,
  so yellow is normal for indices with replicas.
- Container exits at startup on Linux or WSL2? Raise the kernel limit:
  `sudo sysctl -w vm.max_map_count=262144`.

## The parts index

The API defines and builds the index. This directory only runs the container.

- Definition: [`search/parts-index.json`](../../API/src/main/resources/search/parts-index.json)
  (settings, analyzers, mapping) and
  [`search/synonyms.txt`](../../API/src/main/resources/search/synonyms.txt).
- One document for each SKU, with a nested `fitment` object for each vehicle it fits. Stock
  is not indexed. The API reads it live from Postgres.
- Analyzers: English text with a stemmer for names, synonyms at search time only (type-ahead reads
  the same alias file in the API, see the [API README](../../API/README.md#aliases)), and
  edge n-grams for type-ahead on names and part numbers. Part numbers also have an exact,
  case-insensitive keyword field.
- Versioned indices (`parts-<timestamp>`) behind the alias `parts`. A rebuild fills a new
  index and checks the document count. Then it moves the alias in one atomic step and deletes
  all but the last two indices. If a rebuild fails, the alias does not move.
- The API builds the index at startup when the alias is missing. Set
  `SEARCH_INDEX_ON_STARTUP=always` to rebuild at every start, or `never` to turn it off.
- Size with the 50,000-SKU catalog: 488,174 Lucene documents (50,000 parts and 438,174
  nested fitment documents), 28 MB, built in about 9 seconds.

Check it by hand:

```bash
curl 'localhost:9200/_cat/aliases/parts?v'
curl 'localhost:9200/_cat/indices/parts-*?v'
```

Status: container scripts and the index are done. The search queries come next.
