# Testing

Every test of the project runs from one command. Each layer also runs alone. This page says what is tested, how, and
what is left out.

```bash
./test-all.sh
```

It runs, cheapest first, and stops at the first failure:

1. **Frontend:** lint, type check and the unit tests.
2. **API:** all tests. Docker must run, because Testcontainers starts its own databases.
3. **Browser tests:** it starts the system, runs the browser tests and stops it again. A system that was already
   running is used and left running.

`--skip-api`, `--skip-e2e` and `--keep-running` change what it does (`--help` lists them). It needs JDK 21, `npm ci`
done in `Frontend/`, and a Chromium for the browser tests. It never downloads a browser.

## The layers

| Layer | What it checks | Runs with |
|---|---|---|
| API unit and web tests | Rules, validation, error answers, the HTTP layer with mocked services | `API/` (`./mvnw test`) |
| API tests with real stores | Search, the index build, the schema, the seed data. PostgreSQL and Elasticsearch start in Testcontainers. | `API/` |
| Golden queries | Whether real searches return the right parts (see below) | `API/` |
| Frontend unit tests | Composables, the API client and the plain utilities, with typed fakes | `Frontend/` (`npm test`) |
| Browser tests | The search screen, the type-ahead and the vehicle form, against the whole system | `Frontend/` (`npm run e2e`) |

## How relevance is checked

`GoldenQueryTests` runs the searches of a shopper on the real catalog: the committed 50,000 parts and the real
index. Each line of [`golden-queries.tsv`](../API/src/test/resources/golden-queries.tsv) is one search with the
expected answer: a category, words in the names, a part number or a range of totals. The lines cover part types,
material and position words, part numbers, brands, vehicles and every alias.

```bash
cd API && ./mvnw test -Dtest=GoldenQueryTests
```

The test needs Docker and JDK 21, and takes about one minute. A line can be marked as a known failure. It must keep
failing, and when a change makes it pass, the test says so. This way a fix cannot go unnoticed. Each ranking change
since the first golden lines came with new lines first, marked as known failures.

A line may also say that the search should run as a retry (`relaxed: one` or `relaxed: product`). A line without that
mark must run as typed.

## The API tests

- **Real stores in most tests.** The tests use Testcontainers with PostgreSQL and Elasticsearch. A few tests use
  mocks where the layer itself is the subject, such as the OpenAPI test and the controller tests.
- **Fixed synthetic data.** A seeded generator makes the catalog. The output is committed, so every run uses the same
  data. `CommittedSeedDataTests` and `SeedGeneratorTests` check the rules of [data-rules.md](data-rules.md).
- **The contract.** `OpenApiSpecTests` checks that `API/openapi.json` matches what the controllers produce. It needs
  no containers. See [CI and checks](ci.md).
- **The index and the aliases.** `IndexDefinitionTests`, `IndexServiceTests` and `SynonymFileTests` check the mapping,
  the build and the rules of the alias file.
- **Failures.** `PartSearcherFailureTests` and `ApiExceptionHandlerTests` check that a store that cannot answer gives
  a 503, and that other errors stay 500.

## The frontend tests

- **Unit tests** are in `Frontend/tests/`, in folders that match the source (`utils/`, `composables/`, `api/`). They
  run in Node with no browser and no Nuxt, and take about two seconds.
- **The composable tests** replace the API client with a fake and check the hard cases: answers that arrive in the
  wrong order, failures, and the pause before a type-ahead request. A composable that uses a Nuxt function gets a
  stand-in from its test.
- **Typed fakes.** The fake API answers are built with the builders in `tests/helpers/api.ts`. They take the
  generated API types, so a contract change stops the tests from compiling until the fakes follow. `npm run
  typecheck` covers the test files.
- **Browser tests** (Playwright, in `tests/e2e/`) check the search screen end to end: search and results, the
  type-ahead, and the vehicle form, including the case where the lists cannot be loaded. They need the whole system.
  Set `E2E_BASE_URL` for another address, and `E2E_CHROMIUM` to use a Chromium that Playwright did not install.

## What CI runs, and what it does not

CI runs the API tests, the contract checks, and the frontend lint, type check and unit tests. It does not start the
whole system, so the browser tests run locally. The details are in [CI and checks](ci.md).

## Left out on purpose

- **The documentation pages have no tests.** They are not part of the product. A link to a file that is not a page
  goes to GitHub, and the build prints the list.
- **A real outage in a browser.** The 503 page is tested with a faked answer. The test that stops Elasticsearch is in
  [BACKLOG.md](../BACKLOG.md).
- **Accessibility and latency checks.** Also in the backlog.
