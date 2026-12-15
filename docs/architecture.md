# Architecture

How the system is built and how a request moves through it. Read this first. The project READMEs have the
detail of each part, and the rules for the code are in two short documents:
[API code structure](../API/docs/code-structure.md) and [frontend code structure](../Frontend/docs/code-structure.md).

## The parts

```mermaid
flowchart LR
  browser([Browser]) -->|"/api/..."| proxy["Frontend container<br/>nginx + Nuxt SPA :3000"]
  proxy -->|"/api removed"| api["API<br/>Spring Boot :8080"]
  api -->|"ranked ids, facets"| es[("Elasticsearch :9200<br/>derived index")]
  api -->|"records, stock, vehicles"| pg[("PostgreSQL :5432<br/>source of truth")]
  api -.->|"build and rebuild the index"| es
  pg -.->|"batched read"| api
```

| Part | Technology | Owns |
|---|---|---|
| Frontend | Vue 3, Nuxt 3 (SPA), nginx in the container | The screens, and the search state in the URL |
| API | Spring Boot 4, Java 21 | The HTTP contract, the search rules, the index build |
| Search index | Elasticsearch 9.3 | Ranking, facet counts, highlights, suggestions |
| Database | PostgreSQL 17 | The catalog: SKUs, brands, categories, vehicles, fitment and stock |

- The browser calls only `/api/...`. A proxy removes the `/api` prefix. In a container this is nginx, and in
  development it is the Nuxt dev server. The build holds no API address, so there is no CORS set-up.
- The frontend never contacts a data store. Only the API does.
- The API has a second port, 8081, for monitoring (`/actuator/...`). The browser cannot reach it.
- Each data store runs in a container (`local` mode) or elsewhere (`remote` mode). One file chooses:
  [config/README.md](../config/README.md).

## Who owns which data

| Data | Lives in | Why |
|---|---|---|
| SKUs, brands, categories, vehicles, fitment | PostgreSQL | It is the source of truth. The index can always be rebuilt from it. |
| Searchable text, ranking fields, fitment for filtering | Elasticsearch (a copy) | The index is built for ranking and facets. |
| Price and stock | PostgreSQL only | A price or stock change must show at once. The index would be out of date the moment it is written. |
| Search state (text, filters, sort, page) | The browser URL | Back, refresh and a copied link then work. |
| Synonyms (aliases) | `API/src/main/resources/search/synonyms.txt` | One plain file, read by search and by type-ahead. |

## A search: `GET /search`

1. **Controller** (`SearchController`) reads the parameters into a `SearchCriteria`. The `SearchCriteria` checks
   its own values (for example the text length, the number of filter values, the year and the page). A bad value throws, and
   `ApiExceptionHandler` turns that into a 400 problem-details answer.
2. **`SearchService`** turns the criteria into a `PartSearchQuery`. `CategoryMatcher` names the categories
   that the typed words mean, so a more specific name can rank first.
3. **`PartSearcher`** queries the `parts` alias in Elasticsearch. It knows the fields and the ranking, and
   nothing about Postgres. It returns ranked ids, the total, the facet counts and the highlights. When nothing
   matches, it tries again with one word allowed to miss, and then with the last word alone. The answer
   says so (`relaxation`).
4. **`SearchService`** reads the live record of each id in one query (`SkuRepository`), and the stock
   (`InventoryService`). It keeps the order of the index. A hit with no record is skipped, because the index
   is behind.
5. **Controller** maps the result to the `SearchResponse` and returns the JSON.

The page then shows the cards, the filters from the facet counts, and a note when a looser search ran.

## Type-ahead and the vehicle lists

- **Type-ahead** (`GET /search/suggestions`): `SuggestionService` asks `PartSuggester`, which uses the prefix
  fields of the same index (no extra index). The aliases in `SynonymRules` are used too, so "windshield"
  suggests wiper blades. The list holds at most 3 categories, 2 brands and 5 parts.
- **Vehicle lists** (`GET /vehicle/options`): `VehicleService` reads the distinct makes, models and engines
  from the `vehicle` table. It is the same table that the fitment filter of the search uses, so a choice
  always matches.
- **Warehouse count** (`GET /sku/warehouse-check/{code}`): `InventoryService` reads it from Postgres when the
  shopper asks.

## Building the index

`IndexService.rebuild()` builds the index. `IndexStartupRunner` calls it at startup, as
`SEARCH_INDEX_ON_STARTUP` says (`if-missing`, `always` or `never`).

1. Read the SKUs from Postgres in batches of 1,000, with brand, category and fitment.
2. Map each SKU to a `Part`, then to a `PartDocument` (the stored form).
3. Write them to a new index `parts-<timestamp>` (`PartIndex`). The settings, analyzers and mapping are in
   `search/parts-index.json`, and the synonym rules from `search/synonyms.txt` are put into it.
4. Check that the document count equals the SKU count.
5. Move the alias `parts` to the new index in one atomic step. Search never sees a half-built index. The last
   two indices are kept.
6. Refresh the category names of `CategoryMatcher`.

A change to the alias file or the mapping needs a rebuild.

## The data

The catalog is synthetic. `SeedGenerator` (in the API, run by `API/scripts/seed.sh`) makes it from fixed
input files and a fixed seed, so the output is always the same. The result is committed as gzipped CSV in
`DataSources/Postgres/seed`. `run.sh` creates the schema (`migrations/V1__create_schema.sql`) and loads the
files. The rules of the data are in [data-rules.md](data-rules.md).

## The contract between the API and the frontend

The Java records of `controller.dto` are the contract (code first). springdoc turns them into
`API/openapi.json`. `openapi-typescript` turns that file into `Frontend/types/api.generated.ts`, and the
typed client (`Frontend/api/client.ts`) uses those types. A change to a record that the frontend does not
follow does not compile. `./sync-api-types.sh` rebuilds both files. The pre-commit hook runs it, and CI fails
when a committed file is stale.

## Errors

A data store that cannot answer gives a 503 problem-details answer with `Retry-After`. Other Elasticsearch
errors stay 500, so a bug is not hidden. `/livez` checks no store, and `/readyz` checks both. The page shows
the message and a "Try again" button for a 503.

## Layers

| In the API | In the frontend |
|---|---|
| `controller` (HTTP only) | `pages/`, `components/` (show data, handle clicks) |
| `service` (the rules) | `composables/` (load data, keep its state) |
| `postgres`, `elasticsearch` (the stores) | `api/` (the only place with URLs) |
| | `utils/`, `types/` (plain code) |

A call goes down, never up. Lint checks the frontend rules, so a wrong import fails the build. No test checks the
API package rules: they are kept by review.

## Where to look

| You want to see | Open |
|---|---|
| How a search is ranked | `elasticsearch/search/PartSearcher.java` and "How search ranks" in the [API README](../API/README.md) |
| How a more specific category wins | `service/CategoryMatcher.java` |
| The aliases | `API/src/main/resources/search/synonyms.txt` and `elasticsearch/index/SynonymRules.java` |
| The index settings and mapping | `API/src/main/resources/search/parts-index.json` |
| Why a search found what it found | `GET /search?...&debug=true` (the Elasticsearch request) |
| How relevance is checked | `API/src/test/resources/golden-queries.tsv` and `service/GoldenQueryTests.java` |
| The HTTP contract | `API/openapi.json`, or the records in `controller/dto/` |
| The search page | `Frontend/pages/search.vue`, `composables/useSearch.ts`, `composables/useSearchUrl.ts` |
| Type-ahead on the page | `components/search/SearchTextField.vue`, `composables/useSuggestions.ts` |
| The data rules and the generator | [data-rules.md](data-rules.md) and `API/src/main/java/com/example/partsearch/seed/SeedGenerator.java` |
| Every decision with its reason | "Decisions so far" in [AGENTS.md](../AGENTS.md), and "Key technical decisions" in the [README](../README.md) |
| How the project changed, and why | [CHANGELOG.md](../CHANGELOG.md) |
| What is left to do | [BACKLOG.md](../BACKLOG.md) |
