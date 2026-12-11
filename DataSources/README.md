# DataSources

Everything that defines the two data stores. Each store has its own directory.

| Directory | Store | Role |
|---|---|---|
| [Postgres](Postgres) | PostgreSQL | System of record for SKUs, categories, vehicles and fitment |
| [Elasticsearch](Elasticsearch) | Elasticsearch | Derived search index, rebuilt from Postgres |

Data flow: seed files load into Postgres, then an indexer builds a versioned
Elasticsearch index from Postgres and swaps the alias.

Status: both containers and their start/stop scripts work; no schema, seed data or index yet.
