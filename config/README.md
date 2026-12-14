# Configuration

Environment variables, read from a config file by every script and by the API. The file
is chosen with `--config FILE` (on `run.sh` and `stop.sh`) or the `CONFIG_FILE`
environment variable; the default is [local.env](local.env).

| File | Purpose |
|---|---|
| [local.env](local.env) | Defaults: every data store runs as a local container. Development credentials only. |
| [remote.env.example](remote.env.example) | Template for remote data stores. Copy to `remote.env`, which is git-ignored. |

## Variables

| Variable | Meaning |
|---|---|
| `POSTGRES_MODE`, `ELASTICSEARCH_MODE` | `local`: the start script runs a container. `remote`: an existing instance is used and start and stop do nothing. Set independently, so they can be mixed. |
| `POSTGRES_HOST`, `POSTGRES_PORT`, `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD` | Postgres connection. In local mode `POSTGRES_PORT` is also the port published on your machine. |
| `POSTGRES_SSLMODE` | JDBC SSL mode (`disable` locally, `require` for a real remote database). |
| `POSTGRES_MIGRATE_USER`, `POSTGRES_MIGRATE_PASSWORD` | The account that applies the schema migrations. It needs rights to change the schema. The API account does not. Locally both are the container user. |
| `ELASTICSEARCH_URI` | Elasticsearch address. In local mode the container's published port is taken from it. |
| `ELASTICSEARCH_API_KEY` | API key for a remote cluster (empty locally). |
| `SEARCH_INDEX_ON_STARTUP` | When the API builds the search index at startup: `if-missing` (default), `always` or `never`. |
| `ELASTICSEARCH_JAVA_OPTS` | JVM options for the local container (heap size). |
| `API_PORT`, `API_MANAGEMENT_PORT`, `FRONTEND_PORT` | Ports on your machine for the API, the API management port (metrics, health details) and the frontend. |

## Using remote data stores

```bash
cp config/remote.env.example config/remote.env      # then fill in real values
./run.sh --config config/remote.env
```

`remote.env` is git-ignored; never commit real hosts or credentials. A remote
Elasticsearch needs HTTPS and an API key (the API reads `ELASTICSEARCH_API_KEY`; username
and password are not supported). To keep one store local, set only the other store's mode
to `remote`.

For development with watch against any config file:

```bash
./run.sh --dev --config config/remote.env     # starts only the stores that are local
CONFIG_FILE=config/remote.env API/scripts/dev.sh
CONFIG_FILE=config/remote.env Frontend/scripts/dev.sh
```

## Changing ports

Edit the config file: `POSTGRES_PORT`, `ELASTICSEARCH_URI` (for example
`http://localhost:9201`), `API_PORT`, `API_MANAGEMENT_PORT` or `FRONTEND_PORT`.
