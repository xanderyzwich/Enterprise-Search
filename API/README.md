# API

Spring Boot REST API with JPA/Hibernate.

It checks a request, asks Elasticsearch to rank the parts, and reads the live record of each part from
PostgreSQL. It also builds the search index. The overview, with the flows through the code, is in
[docs/architecture.md](../docs/architecture.md).

The API uses the data stores in [DataSources](../DataSources/README.md).

## Build

Spring Initializr generated the project:

- Spring Boot 4.2.0, Java 21, Maven (wrapper included)
- Package `com.example.partsearch`

Dependencies:

- Web (MVC), Validation, Spring Data JPA, PostgreSQL driver
- Flyway, for tests only. The tests apply the migration files to a test database. The
  API never migrates the database. See [DataSources/Postgres](../DataSources/Postgres/README.md).
- Elasticsearch client starter. It brings the official `elasticsearch-java` client.
  The project does not use Spring Data Elasticsearch.
- Actuator and Micrometer Prometheus
- Testcontainers, for tests
- Spring Boot DevTools. It restarts the app when compiled classes change. The packaged
  jar does not include it.

Build and test the API. Java 21 is necessary. If Java 21 is not your default JDK, set
`JAVA_HOME` for the command:

```bash
JAVA_HOME=/path/to/jdk-21 ./mvnw verify
```

The tests use Testcontainers. Your user must have access to the Docker daemon.

## Seed data

`API/scripts/seed.sh` generates the synthetic catalog (50,000 SKUs by default) as gzipped CSV files in
`DataSources/Postgres/seed`. It needs only JDK 21. The input files and the method are in
[src/main/resources/seed](src/main/resources/seed/README.md). Postgres loads the files with
`DataSources/Postgres/load.sh`.

## Configuration

The API reads these environment variables. The defaults match `config/local.env`:

- `POSTGRES_HOST`, `POSTGRES_PORT`, `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD`,
  `POSTGRES_SSLMODE`
- `ELASTICSEARCH_URI`, `ELASTICSEARCH_API_KEY`
- `API_MANAGEMENT_PORT`

The file `src/main/resources/application.properties` maps them. The API does not run
database migrations. Run `DataSources/Postgres/migrate.sh` (`./run.sh` does it for a local
database).

## Run locally with watch

Start the local data stores from the repository root. Skip this step for remote stores.
Then start the API:

```bash
./run.sh --dev
API/scripts/dev.sh              # watch mode
API/scripts/dev.sh --no-watch   # your IDE does the building
```

`scripts/dev.sh` does these tasks:

- It reads the config file (`CONFIG_FILE`, default `config/local.env`).
- It finds a JDK 21 or newer. It does not change your default Java.
- It runs the API on port 8080 (`API_PORT`).
- DevTools restarts the app when compiled classes change.
- A loop recompiles the project when a source file changes.

To check the API, run `curl localhost:8080/readyz`. The response shows the status of
PostgreSQL and Elasticsearch.

## Health and monitoring

The API uses Spring Boot Actuator. It serves two ports.

| Port | Path | Purpose |
|---|---|---|
| 8080 (`API_PORT`) | `/livez` | Liveness: the process works. It checks no data store. |
| 8080 (`API_PORT`) | `/readyz` | Readiness: the API can serve requests. It checks PostgreSQL and Elasticsearch. |
| 8081 (`API_MANAGEMENT_PORT`) | `/actuator/health` | All health components |
| 8081 (`API_MANAGEMENT_PORT`) | `/actuator/info` | Build name, version and time |
| 8081 (`API_MANAGEMENT_PORT`) | `/actuator/metrics` | JVM, HTTP and connection pool metrics |
| 8081 (`API_MANAGEMENT_PORT`) | `/actuator/prometheus` | The same metrics in Prometheus format |

- Liveness must not depend on a data store. If it did, a database outage would make an
  orchestrator restart all healthy API instances.
- The frontend proxy sends only `/api/...` to port 8080. The management port is not
  reachable from the browser. Both ports bind to localhost.
- Other Actuator endpoints (`env`, `heapdump`, `shutdown`) are not exposed.
- The build time in `/actuator/info` shows 1980-02-01. The Initializr pom sets a fixed
  timestamp for reproducible builds.

## Run as a container

```bash
API/scripts/start.sh   # builds the image, starts the container, waits until healthy
API/scripts/stop.sh
```

The [Dockerfile](Dockerfile) builds the jar with Maven in a JDK 21 image. It runs the jar
in a JRE 21 image as a non-root user. The image build does not run the tests, because
they need Docker. Run `./mvnw verify` separately.

`scripts/start.sh` connects to a local store by its Compose service name. It connects to a remote
store at the host in the config file. Any mix of local and remote stores works. The
container listens on `API_PORT` (default 8080) and `API_MANAGEMENT_PORT` (default 8081),
on localhost only. Its health check calls `/readyz`.

## Code layout

The code uses Lombok to cut boilerplate (constructors for injection, getters on the entities,
loggers). Your IDE needs the Lombok plugin and annotation processing turned on.

Packages are layers. Each layer has its own types, and the service maps between them. The rules for the packages are in
[docs/code-structure.md](docs/code-structure.md).

| Package | Job | Types |
|---|---|---|
| `controller` | HTTP only: parse the request, call a service, return a response | `SearchController` and the other controllers |
| `controller.advice` | One error shape for the API (RFC 9457 problem details) | `ApiExceptionHandler` |
| `controller.dto` | The JSON the controllers return (and what OpenAPI describes) | `SearchResponse`, `WarehouseCheckResponse`, `SuggestionsResponse`, `ProblemResponse` |
| `config` | Application-wide setup | `OpenApiConfig` |
| `service` | Business logic | `SearchService` (a search, end to end), `CategoryMatcher` (a more specific category ranks first), `SuggestionService`, `VehicleService`, `InventoryService` (live stock), `IndexService` (builds the index) and `IndexStartupRunner` (builds it at startup) |
| `service.dto` | What the services take and return | `Part`, `SearchCriteria`, `SearchPage`, `Suggestion`, `VehicleOptions`, `WarehouseStock`, `IndexResult` |
| `service.exception` | Business failures the controllers handle | `SearchUnavailableException`, `SkuNotFoundException` |
| `postgres.repository` | Reads Postgres (Spring Data, read only) | `SkuRepository`, `InventoryRepository`, `VehicleRepository`, `CategoryRepository` |
| `postgres.entity` | The rows, as JPA entities | `SkuEntity`, `BrandEntity`, `CategoryEntity`, `InventoryEntity`, `VehicleEntity` |
| `elasticsearch.index` | Builds and manages the index: settings, mapping, alias, and the synonym rules | `PartIndex`, `IndexDefinition`, `SynonymRules` |
| `elasticsearch.index.entity` | What is stored in an index | `PartDocument` |
| `elasticsearch.search` | Queries the index | `PartSearcher`, `PartSuggester` |
| `elasticsearch.search.dto` | What goes into and comes out of a search | `PartSearchQuery`, `PartSearchResult`, `PartSuggestions` |
| `elasticsearch.exception` | Store failures a caller can retry | `IndexUnavailableException` |
| `seed` | The seed data generator (a tool) | `SeedGenerator` |

Not Java, in `src/main/resources/`: `search/` (the index mapping `parts-index.json` and the aliases `synonyms.txt`), `seed/` (the
input files of the generator) and `application.properties`.

Calls go down: `controller`, then `service`, then `postgres` or `elasticsearch`. A store
package never imports a service. Inside `elasticsearch`, `search` may use `index` (it reads the
alias name), and `index` never uses `search`. `entity` means something stored, and `dto` means
data passed in or out. Each name means the same in every layer. No test checks these rules: they are kept by review.

## Search index

`IndexService` builds the index from Postgres. It reads SKUs in batches of 1,000. Brand,
category and fitment load in batches, not one by one. It maps each SKU to a `Part`, then to
a `PartDocument`, and writes them to a new versioned index. Then it moves the alias `parts`. The design is in [DataSources/Elasticsearch](../DataSources/Elasticsearch/README.md).

`search.index.on-startup` (environment variable `SEARCH_INDEX_ON_STARTUP`) controls the build
at startup: `if-missing` (default), `always` or `never`. If the build fails, the API logs the
error and keeps running.

## Endpoints

The browser calls these under `/api`. The frontend proxy removes `/api`, so the API itself
serves the paths below. Nouns are singular for one item, and the identifier comes last.

| Path | Purpose |
|---|---|
| `GET /search` | Search and facets |
| `GET /search/suggestions` | Type-ahead for the search box |
| `GET /vehicle/options` | The values for the vehicle dropdowns |
| `GET /sku/warehouse-check/{code}` | Warehouse count of one part, loaded when the shopper asks |

`GET /search` parameters (all optional):

| Parameter | Meaning |
|---|---|
| `q` | Words, a part number, or the start of a part number (at most 200 characters) |
| `make`, `model`, `year`, `engine` | The vehicle. A part must fit it, or be universal. Give any of them |
| `category`, `brand`, `brandType` | Filters. Repeat a parameter to allow several values (OR, at most 50: the most values a facet lists). `brandType` is `OEM` or `AFTERMARKET` |
| `minPrice`, `maxPrice` | Price range |
| `sort` | `relevance` (default), `price-asc` or `price-desc` |
| `page`, `pageSize` | Page 1 is the first. `pageSize` is 1 to 100 (default 24). Results after position 10,000 cannot be paged |
| `debug` | `true` adds the Elasticsearch request and its time to the response |

The response has `total`, `page`, `pageSize`, `items` and `facets` (`category`, `brand`,
`brand_type`, `price`). Each item has the part number, name, brand, brand type, category,
price, `onHand`, `inStock`, `highlightedName` (matches in `<mark>` tags), a description
`snippet`, `interchangeGroupId` and `universal` (the part fits any vehicle). The response also has `relaxation` when a looser search ran (see Ranking). Highlights are HTML-escaped; the only tags are `<mark>`. Price and stock come from Postgres, not from the index.

A facet counts its values without its own filter, so choosing one brand still shows the
other brands.

### Type-ahead: `GET /search/suggestions?q=brake+pa`

Returns `{ "suggestions": [{ "type", "text", "skuCode" }] }`. The list has at most 3 categories,
2 brands and 5 parts, in that order. `type` is `CATEGORY`, `BRAND` or `PART`. `skuCode` is only for
a part. Text under two characters gives an empty list without asking Elasticsearch.

- A part is found in one of two ways. Every typed word starts a word of its name (the last word
  may be unfinished). Or its part number starts with the text.
- Only active parts are offered. The search uses the prefix fields of the index, so it needs no
  extra index.
- A category or brand is offered only when each typed word starts a word of its own name.
  Without this rule, `catal` would offer every brand that sells a catalytic converter.
- The names in [`search/synonyms.txt`](src/main/resources/search/synonyms.txt) work here too, so a
  counter rep who types the old name still gets the catalog's name. `windshield` offers the wiper
  categories and parts. A part found only through an alias ranks below one that has the typed words.
  An alias and more words work as well (`headlamp bul` finds the headlight bulbs). A category is also
  offered when its name is inside an alias (`starting motor` means `starter motor`, and the
  category is `Starters`). A brand never is.
- A plural typed word finds a singular name (`shocks` finds `Shock Absorber`), and a plural ending
  does not stop a category from fitting (`assembly` fits `Headlight Assemblies`).
- A name shared by several parts appears once.

### Vehicle dropdowns: `GET /vehicle/options?make=Honda&year=2015`

Returns `{ "makes": [...], "models": [...], "engines": [...] }`, sorted, from the `vehicle` table.
The lists are for a form that is filled from the top down:

- `makes` are all makes.
- `models` are the models of the given `make`.
- `engines` are the engines of the given `make` and `model`.
- A `year` narrows all three lists.

The form calls this endpoint again each time a choice changes. The values are exact, so they match
the `make`, `model` and `engine` filters of `/search`. A `year` outside 1900 to 2100 is a 400.
A combination that matches nothing gives empty lists.

Errors are [problem details](https://www.rfc-editor.org/rfc/rfc9457) (`application/problem+json`):

| Status | When | Notes |
|---|---|---|
| 400 | Wrong input | `detail` says which parameter |
| 404 | Unknown part | |
| 503 | Elasticsearch or Postgres cannot answer, or the index does not exist yet | Has a `Retry-After: 5` header, `code` (`search-unavailable` or `catalog-unavailable`) and `retryable: true`. The frontend can show "try again" and retry. The body names no hosts; the log has the cause |
| 500 | A bug, for example Elasticsearch rejecting a query | Not hidden as 503 |

```bash
curl 'localhost:8080/search?q=brake+pads&make=Honda&model=Civic&year=2015'
curl 'localhost:8080/search?q=hon-bp&brandType=OEM&sort=price-asc&debug=true'
curl 'localhost:8080/search/suggestions?q=brake+pa'
curl 'localhost:8080/vehicle/options?make=Honda&year=2015'
curl 'localhost:8080/sku/warehouse-check/HON-BP-10001'
```

## OpenAPI

The API describes itself in OpenAPI 3.1. The description comes from the controllers and the
response records (springdoc). It is committed as [openapi.json](openapi.json), and the frontend
builds its TypeScript types from that file. The running API also serves it at `/v3/api-docs`.

- **Change an endpoint or a response record, then run `./sync-api-types.sh`** in the repository
  root. The pre-commit hook does this for you (see [CI and checks](../docs/ci.md)).
- `OpenApiSpecTests` fails when `openapi.json` is stale. It needs no database or Elasticsearch,
  and takes a few seconds. `scripts/generate-openapi.sh` rewrites the file.
- Every response field is **required**, except the fields listed in `OpenApiConfig.OPTIONAL_FIELDS`
  (`snippet`, `debug`, `relaxation` and the error fields). Add a field there when the API may leave it out.
- Give a text field with fixed values `@Schema(allowableValues = {...})`. The frontend then gets a
  union type such as `"OEM" | "AFTERMARKET"`.
- Declare every response of an endpoint with `@ApiResponse`, including `200`. springdoc adds no
  default `200` when any `@ApiResponse` is present. Errors use `ProblemResponse`, which only
  describes the body: the real body is a Spring `ProblemDetail`.
- The server URL is `/api`, the path the browser uses.

## How search ranks

- A vehicle is a filter, not a score. Universal parts always pass it.
- Only active parts are searched.
- A part number match ranks above name matches, and name matches rank above brand, category
  and description matches.
- One or two words must all match. With more words, 75% must match. A synonym group such
  as "brake pad, brake pads" counts as one word, so "ceramic brake pads" needs both clauses.
- A part whose category holds the whole typed phrase gets a bonus, and a part whose name holds
  it gets a smaller one. "synthetic oil" then ranks the Synthetic Oil category above the Oil Filters
  ("Synthetic Oil Filter"), which name both words in a short name.
- The more specific category name wins. `CategoryMatcher` finds the categories whose every word is in the
  text ("oil filter" names Oil Filters; "oil" alone names none, so it stays general). A name with more
  words gets a bigger boost. The last word is the product and the words before it describe it, so a
  category ending with the last word of the text gets a bonus: "synthetic oil filter" gives Oil Filters,
  not Synthetic Oil. A category also counts when it holds the last word and more than half of its own words
  are in the text (two at least): "brake pad hardware" gives Brake Hardware Kits, not the pads. Aliases are read first ("cam belt" as "timing belt"). It is a boost, never a filter.
- The department name is searched too, with a low weight: "suspension" or "lighting" finds the parts of
  that department. A name in a part name still ranks higher.
- When a search of two or more words finds nothing, it runs once more with one word allowed to miss.
  A search with a misspelled word ("brake pds") finds the parts of the other word. (With three words or more,
  75% of the words must match already, so "spark plug set" needs no retry.)
  With three words or more and still nothing ("oil pan gasket": "oil" and "pan" are in no part), the last
  word is searched alone, because the last word is the product.
- The response says when a retry gave the results: the optional `relaxation` field has a `kind`
  (`ONE_WORD_MAY_MISS` or `PRODUCT_WORD_ONLY`) and the `searchedText` (for the second kind, the last word). It is
  absent when the search ran as typed, and when even the retries found nothing. The page shows a quiet line.
- Aliases: [`search/synonyms.txt`](src/main/resources/search/synonyms.txt) holds the names a
  shopper may use for a part, so a counter rep can type what the customer said. An old name
  (`generator`, `cam belt`, `sealed beam`), slang (`blinker`), a UK spelling (`windscreen`,
  `silencer`) and a short form (`o2 sensor`) all find the catalog's part. See "Aliases" below.
- Equal scores sort by price, then id, so the order does not change between calls.

## Golden queries

`GoldenQueryTests` runs the searches a shopper makes on the real catalog: the committed 50,000-part
seed, loaded with COPY, and the real index. It takes about one minute. Each line of
`src/test/resources/golden-queries.tsv` is one test: a query, an optional vehicle and what the best
answer is (a category, words in the names, a first part number, a part number prefix or a range of totals).

A line with a note in the last column is a known failure. It must fail. When a change makes it pass,
the test fails and asks you to remove the note, so a fix is never missed. Add a line when you find a
bad result, mark it as known, and then fix it.

## Aliases

`search/synonyms.txt` is the one list of alternative names. Search and type-ahead both read it
through `SynonymRules`, so they cannot disagree. A line has one of two forms:

```text
alternator, generator                 # all the terms mean the same
cam belt, cambelt => timing belt      # an alias: the left side finds the right side, not the reverse
```

- **Write an alias one way.** The left side is what is said, the right side is what the catalog
  calls the part. An equal line makes a short term pull in a longer one: "wiper" would mean
  "wiper blade", and a search for "windshield wiper motor" returned blades. Use an equal line only
  when the catalog really uses every term.
- **The right side is a catalog name.** Check the part names and categories in the seed data first
  (an alias for a part the catalog does not have finds nothing).
- **Longest left side wins.** "windshield wiper motor" is read as a whole, not as "windshield" and
  "wiper motor".
- **A term is on the left side of one alias line only.** A test fails when it is on two, or when it is
  also in an equal line.
- **After a change, rebuild the index** (`SEARCH_INDEX_ON_STARTUP=always`), because the rules are
  part of the index analyzers. The unit tests of the file need no containers.
- Not covered: misspellings ("brake pds"). They need fuzzy matching, which is a different feature.

## Observing a search

- `debug=true` returns the Elasticsearch request.
- Each search writes one log line with the text, vehicle, filters, hit count and times.
- Metrics on the management port: `search.requests` (a timer), `search.zero.results`,
  `search.stale.hits` (hits that are in the index but not in Postgres) and `api.unavailable`
  (tagged with `code`, counts every 503).
- Every 503 writes one error line, for example `search-unavailable for GET /search?q=pads: ConnectTimeoutException ...`.

```bash
curl localhost:8081/actuator/metrics/search.requests
docker logs enterprise-search-api-1 2>&1 | grep 'search q='
```

Status: the API runs in watch mode and as a container, builds the search index and serves
search. Not built: suggestions, a single-SKU endpoint, and the index health check.
