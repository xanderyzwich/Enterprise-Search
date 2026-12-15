# Key decisions

The decisions that shaped the system, each with its reason and what it costs. The [README](../README.md) has the short
list. The table of every decision, in the order it was made, is in [AGENTS.md](../AGENTS.md). The rules of the synthetic
data are in [data-rules.md](data-rules.md).

## Search

- **Relevance before features.** The exercise rates relevance above the number of features. Every ranking
  change is checked against the [golden queries](testing.md#how-relevance-is-checked).
- **A vehicle is a filter, not a score.** A part fits the chosen vehicle or is universal. Fitment is a `nested`
  field, so make, model and year match on one vehicle. Cost: a near fit never shows.
- **Aliases are one plain file.** [`synonyms.txt`](../API/src/main/resources/search/synonyms.txt) holds the names
  a counter rep may hear ("windshield", "cam belt", "generator"). Search and type-ahead read the same file, so
  they cannot disagree. A rule goes one way, from the said name to the catalog name. Cost: a change needs an
  index rebuild, and misspellings are not covered.
- **The more specific name wins.** A category named by the typed words gets a boost, and the last word is the
  product ("oil filter" is a filter, not oil). It is a boost, never a filter, so a wrong guess hides nothing.
- **A search that finds nothing tries again.** First with one word allowed to miss, then with the product word
  alone. The response says which retry gave the results, and the page shows a quiet line. Cost: the shopper may
  not notice it.
- **Facets use a post filter.** Each facet leaves out its own filter, so the shopper still sees the other values.
  Paging stops at 10,000 results (the Elasticsearch window), and the screen stops there too.

## Architecture

- **Elasticsearch and PostgreSQL together.** PostgreSQL holds the source data. Elasticsearch holds a derived
  index that the team can rebuild at any time. Elasticsearch has no multi-document transactions, and a mapping
  change needs a reindex.
- **The index returns ids. PostgreSQL returns the details.** Price and stock are always current, and the index
  never holds them. Cost: one extra query for each page.
- **Versioned indices behind an alias.** The API builds a new index and then moves the alias, so the old index
  serves until the new one is ready. A failed build leaves the alias alone.
- **A store that cannot answer gives 503.** The body is a problem detail with `Retry-After`. Other Elasticsearch
  errors stay 500, so a bug is not hidden. The liveness check asks no store, so an outage does not restart
  healthy instances.
- **The API contract is code-first.** The OpenAPI file and the frontend types are generated and committed. A
  pre-commit hook regenerates them, and CI fails when they are stale.
- **Layers, and calls go down only.** The API packages follow the roles (controller, service, stores), and the
  frontend has lint rules for its layers (pages, composables, API client, utils).
- **The URL holds the search state.** A refresh or a shared link shows the same search. The screen uses native
  HTML first. Part text is never inserted as HTML: the highlight is built from text and `<mark>` elements.
- **One configuration file, and the browser calls only `/api`.** Each store runs locally in a container or
  remotely. A proxy sends the browser's call to the API, so the build holds no API address and there is no CORS.

## Quality

- **Real databases in most tests.** The API tests use Testcontainers with PostgreSQL and Elasticsearch. A few
  tests use mocks where the layer itself is the subject, such as the OpenAPI test and the frontend composables.
- **Fixed synthetic data.** A seeded generator makes 50,000 SKUs in groups of one OEM part and its aftermarket
  alternatives, with fitment and stock. The output is committed, so every run uses the same data, and a
  validation test checks the rules.
- **Browser tests run against the whole system.** Playwright checks the search screen end to end. CI runs the
  API tests, the contract checks and the frontend lint, type check and unit tests. It does not start the
  whole system, so the browser tests run locally. `./test-all.sh` runs everything, including them. The fake API
  answers in the frontend tests are built from the generated API types, so a contract change breaks them at
  compile time.

## Left out on purpose

- **Lexical search, with hybrid and vector search left out.** Relevance was measured before any optional
  feature was added. The measured gaps (misspellings, general one-word searches, ties between categories) are
  not ones that embeddings fix. The names are short and structured, so keyword search with a maintained alias
  file already ranks them well. An embedding model would add infrastructure that breaks the one-command start.
  Part numbers must stay an exact match in any case. This is an unpaid proof of concept with limited time.
  Elasticsearch's built-in models need a paid license or a trial, and its fusion feature is reported to need
  one too. The free route (a small model that we run, and our own code to fuse the two rankings) is about a
  week of work. The path to hybrid search is open: keep lexical as the base, add a vector field, fuse the two
  rankings, and use the golden queries to check it.
- **No observability stack.** Prometheus, Grafana, tracing and alerting each add containers and break "Docker
  is the only prerequisite". The API exposes Prometheus metrics on a separate management port, so connecting
  one is a small step.
- **No cart, checkout or cloud deployment.** The exercise puts the first two out of scope and the third is
  optional. The demo runs from the owner's machine. The configuration already supports remote data stores.
- **Known limits.** Misspellings need fuzzy matching. A one-word search such as "brake" does not choose
  between categories, because no popularity data exists. These and the next work are in [BACKLOG.md](../BACKLOG.md).
