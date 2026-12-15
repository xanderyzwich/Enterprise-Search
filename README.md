# Enterprise Retail Search POC

A product search proof of concept for 50,000 auto-part SKUs. All data is synthetic. The exercise text is in
[Requirements.md](Requirements.md).

This project was built with an AI coding agent (Claude Code), which the exercise allows. The owner set the working
agreements, reviewed every change, and made every push and pull request. [AGENTS.md](AGENTS.md) holds the agreements
and every decision, and [CHANGELOG.md](CHANGELOG.md) records each change.

The documentation is also a website: open http://localhost:3000/docs/ when the system runs, or use the **Docs** link
in the header of the app.

## Setup instructions

Prerequisite: Docker with Compose.

```bash
./run.sh
```

This command builds and starts PostgreSQL, Elasticsearch, the API and the frontend.
The first start builds two images and takes a few minutes. Then open
http://localhost:3000, or call the API alone: `curl 'localhost:3000/api/search?q=brake+pads'`.

To stop the system, run `./stop.sh`. Add `--volumes` to delete the local data.

More run options are in the project READMEs:

- [API](API/README.md): watch mode, tests, container
- [Frontend](Frontend/README.md): hot reload, lint
- [Data stores](DataSources/README.md): run one store, reset a store
- [Configuration](config/README.md): remote PostgreSQL or Elasticsearch, ports

If the start fails:

- Docker reports `permission denied`: add your user to the `docker` group. Log in again.
- Elasticsearch stops at start-up on Linux: run `sudo sysctl -w vm.max_map_count=262144`.

## Architecture

| Component | Technology | Task |
|---|---|---|
| Frontend | Vue 3, Nuxt 3.21 (SPA mode) | Search screen |
| API | Spring Boot 4.2, Java 21, JPA/Hibernate | Receives search requests, queries the index, reads the records |
| Search index | Elasticsearch 9.3 | Full-text search, facets, suggestions, highlights |
| Database | PostgreSQL 17 | Source data for SKUs, categories, vehicles and fitment |

```mermaid
flowchart LR
  browser([Browser])
  subgraph docker["Docker Compose (local mode)"]
    subgraph fe["Frontend container"]
      proxy["nginx + Nuxt SPA :3000"]
      docs["/docs/ pages<br/>static files"]
    end
    api["API container<br/>Spring Boot :8080"]
    es[("Elasticsearch container :9200<br/>derived index")]
    pg[("PostgreSQL container :5432<br/>source of truth")]
  end
  browser -->|"/ and /api/..."| proxy
  proxy --> docs
  proxy -->|"/api removed"| api
  api -->|"ranked ids, facets"| es
  api -->|"records, stock, vehicles"| pg
  api -.->|"build and rebuild the index"| es
  pg -.->|"batched read"| api
```

Everything inside the Docker box runs in Docker. In `remote` mode a data store runs elsewhere, and its container is not
started ([config/README.md](config/README.md)).

Request flow:

1. The frontend sends a search request to the API.
2. The API queries Elasticsearch. Elasticsearch returns ranked SKU ids, facet counts and highlights.
3. The API reads the full records for these ids from PostgreSQL in one query.
4. The API returns the result to the frontend.

The frontend never contacts Elasticsearch.

[docs/architecture.md](docs/architecture.md) has the flows through the code (search, type-ahead,
index build), who owns which data, and a map of where to look.

## Sample queries

Type these in the search box at http://localhost:3000, or send them to the API:

```bash
curl 'localhost:3000/api/search?q=windshield+wiper'
curl 'localhost:3000/api/search?q=brake+pads&make=Honda&model=Civic&year=2015'
```

| Query | What it shows | Best results |
|---|---|---|
| `windshield wiper` | An old name finds the catalog's name. Typing `windshield` alone completes to Wiper Blades. | Wiper Blades |
| `cam belt`, `generator` | Aliases: names a customer may say. | Timing Belts, Alternators |
| `synthetic oil` | The category named by the words ranks first. | Synthetic Oil |
| `oil filter`, `synthetic oil filter`, `engine oil filter` | The last word is the product, so these are filters. | Oil Filters |
| `brake pad hardware` | Hardware for pads, not the pads. | Brake Hardware Kits |
| `oil pan gasket` | No part has "oil" and "pan". The search looks for the product, and a note says so. | Gaskets and Seals |
| `brake pds` | A misspelled word. A part may lack one word, and a note says so. | Brake parts |
| `spark plug set` | Three words: most of them must match, so "set" does not hide the plugs. | Spark Plugs |
| `suspension` | A department name finds the parts in it. | Suspension parts (Bushings, Sway Bar Links first) |
| `TOY-IS-17919` | A part number is an exact match. | One part |
| `brake pads` for a 2015 Honda Civic | A vehicle is a filter: the part fits it or is universal. | 25 parts |

How these searches are checked is in [Testing](docs/testing.md#how-relevance-is-checked).

## Key technical decisions

Each item has the reason, and the cost where there is one. The detail of each is in the
[full decision list](docs/decisions.md).

1. **Relevance before features.** The exercise rates relevance above the number of features. Every ranking change is
   checked against a list of real searches ([how](docs/testing.md#how-relevance-is-checked)).
2. **Two stores, one source of truth.** PostgreSQL holds the data. Elasticsearch holds a copy that can be rebuilt. The
   index returns ids, and PostgreSQL returns the details, so price and stock are always current. Cost: one extra
   query for each page.
3. **The index is rebuilt behind an alias.** The API builds a new index and then moves the alias, so a failed build
   leaves search as it was.
4. **A vehicle is a filter, not a score.** A part fits the chosen vehicle or is universal. Fitment is a `nested`
   field, so make, model and year match on one vehicle. Cost: a near fit never shows.
5. **Aliases are one plain file.** Search and type-ahead read the same names ("cam belt", "generator"), so they
   cannot disagree. Cost: a change needs an index rebuild, and misspellings are not covered.
6. **Ranking helps and never hides.** A category named by the typed words gets a boost, and the last word is the
   product ("oil filter" is a filter, not oil). A search that finds nothing tries again with a looser rule and says so.
7. **Facets use a post filter.** Each facet leaves out its own filter, so the shopper still sees the other values.
8. **Failures are visible.** A store that cannot answer gives a 503 with `Retry-After`. Other errors stay 500, so a
   bug is not hidden. The liveness check asks no store, so an outage does not restart healthy instances.
9. **Tools check the contract and the layers.** The OpenAPI file and the frontend types are generated from the code,
   and lint enforces the layers, so a wrong change fails the build.
10. **The browser calls only `/api`, and the URL holds the search.** There is no CORS set-up, and a refresh or a
    shared link shows the same search. Part text is never inserted as HTML.
11. **Real stores in the tests, and known failures stay known.** The API tests start PostgreSQL and Elasticsearch. A
    known bad result must keep failing, and the test says when a change fixes it, so a fix is never missed.
12. **Left out on purpose.** Hybrid and vector search: this is an unpaid proof of concept with limited time, and the
    measured gaps are not ones that embeddings fix. The path is open. Also no observability stack, no cart and no
    cloud deployment (the demo runs locally). The known limits are in [BACKLOG.md](BACKLOG.md).

[Full decision list](docs/decisions.md)

## More documentation

- [Architecture](docs/architecture.md): the parts, the flows, the layout of the repository
- [Testing](docs/testing.md) and [CI and checks](docs/ci.md)
- [Configuration](config/README.md), [API](API/README.md), [Frontend](Frontend/README.md) and
  [data stores](DataSources/README.md)
- [Documentation site](site/README.md)
- [CHANGELOG.md](CHANGELOG.md) and [BACKLOG.md](BACKLOG.md)
