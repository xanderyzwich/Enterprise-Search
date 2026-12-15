# DataSources

Everything that defines the two data stores. Each store has its own directory.

| Directory | Store | Role |
|---|---|---|
| [Postgres](Postgres) | PostgreSQL | System of record for SKUs, categories, vehicles and fitment |
| [Elasticsearch](Elasticsearch) | Elasticsearch | Derived search index, rebuilt from Postgres |

Data flow: seed files load into Postgres, then an indexer builds a versioned
Elasticsearch index from Postgres and swaps the alias.

## Running a single store

From the repository root:

```bash
DataSources/Postgres/setup.sh              # Postgres: start, create the schema, load the catalog
DataSources/Postgres/start.sh              # start and wait until healthy
DataSources/Postgres/stop.sh               # stop, keep the data
DataSources/Postgres/stop.sh --volumes     # stop and delete the data (a reset)
```

`DataSources/Elasticsearch/` has the same three scripts. Both read `config/local.env`
unless `CONFIG_FILE` names another file, and do nothing for a store whose mode is
`remote` (see [config/README.md](../config/README.md)). Details, ports and troubleshooting
are in each store's README.

## Troubleshooting

- `docker pull` fails with `docker-credential-desktop` not found (WSL): the Docker config
  names a credential helper that is not installed. If `~/.docker/config.json` contains
  only `{"credsStore": "desktop"}`, delete the file. Public images need no login.

Status: `./run.sh` starts both stores. Postgres gets its schema (`Postgres/migrations/`) and the catalog
(`Postgres/seed/`). The API builds the Elasticsearch index from Postgres when it starts (see
[the API README](../API/README.md)).
