# Backlog

Upcoming work. Add the reason when you add an item, so it still makes sense later. When an item is
done, move it to "Done" with the pull request that did it. Written in simple English, like the other
docs (see [AGENTS.md](AGENTS.md)).

## Next up

### Search quality

- [ ] **Misspellings** ("brake pds", "alternater"). The alias file does not cover them. Needs fuzzy
  matching, with care for part numbers (fuzzy matching must not touch them).
- [ ] **A relaxed search is not marked.** When a search finds nothing, it runs again with one word allowed to miss
  ("brake pds" finds all brake parts). With three words or more it then searches the last word alone
  ("xxyy zzqq blade" shows blades). The response could say so, and the page could show "No exact match". This
  changes the API contract, so it needs a design check first.
- [ ] **Ties between categories.** "mount" ranks Phone Mounts before Engine Mounts, and "brake" returns Brake Hoses.
  Equal scores sort by price. A popularity signal (sales, stock) or a category order for an auto parts counter
  would decide it. The seed has no such data, and the order is a product decision.
- [ ] **Type-ahead prefix fields do not stem.** `name.prefix` has no stemmer, so a plural typed word finds
  nothing unless the code tries the singular (`PartSuggester.singularLastWord`). Check if stemming the prefix
  analyzer is cleaner.
- [ ] **A typed alias with more words after it** works only for the first matching term. Check searches such as
  "windshield wiper blades front" in the type-ahead.

### Testing

- [ ] **Type the frontend test fakes with the generated API types** (`SearchResponse`, `Problem` and so on), so a
  contract change breaks them at compile time. Today the fakes in `Frontend/tests/helpers/api.ts` accept any shape.
- [ ] **More than 20 values in one filter list.** The API answers 400, and the UI has no guard. A person has to tick
  21 boxes of one list. Decide: disable the extra boxes, or show a message. Test it.
- [ ] **A real outage browser test.** Stop Elasticsearch and check the alert. The 503 test today uses a
  hand-written body.
- [ ] **One command for everything.** A root `./test-all.sh`: API tests, frontend lint, type check and unit tests,
  start the system, run the browser tests, stop it. CI does not start the whole system, so nothing runs the
  browser tests automatically.
- [ ] **Accessibility scan** of both screens (`@axe-core/playwright`).
- [ ] **A rough latency check** of search and type-ahead on the 50,000 parts.

### Frontend and structure

- [ ] **Import order lint.** `~/` imports before libraries is a review rule only. No import-order plugin is
  installed. See `Frontend/docs/code-structure.md`.
- [ ] **Remembered vehicle** ("My vehicle" across pages and visits): a small composable with `useLocalStorage`
  from VueUse. Add a store such as Pinia only when several client states are shared between pages. The search
  filters already survive a refresh, because they live in the URL.

### Interview

- [ ] **Demo and trade-offs outline.** 8 to 10 searches, the main trade-offs, and the known limits (misspellings,
  the unmarked retry, category ties). The README has the decisions and the sample queries.

## Ideas, not decided

- A part detail page, and the alternatives of a part (both are optional in [AGENTS.md](AGENTS.md)).
- Alias coverage for brands and for vehicle terms (for example "Chevy" for Chevrolet).
- A "did you mean" line when a search finds nothing.
- Hybrid or vector search. Left out on purpose (see the README). The free route is about a week of work. A
  throwaway experiment (embed the part names with a small local model in a script, compare with lexical search on
  30 natural-language queries) would give evidence for one to two days.

## Done

- README: sample queries, how relevance is checked, and the key technical decisions in four groups (branch
  `docs/readme-examples-decisions`).
- Retry the Maven download in the API checks, and cache it (PR #15).
- Precision golden lines (attributes in the names, 48 names of two or three words), the product word in the
  category matcher ("brake pad hardware"), and the product-alone retry ("oil pan gasket") (PR #16).
- More specific category names rank first (`CategoryMatcher`): "engine oil filter" and "synthetic oil filter"
  give Oil Filters (PR #14).
- Golden queries on the 50,000-part seed, the phrase bonus, searchable departments, the retry when nothing is
  found, and the text and page limits of the UI (PR #13).
- Aliases for old and slang names, and type-ahead that uses them (PR #12).
- Escape the part name when a search has no name highlight (PR #11).
- Frontend restructure: typed API client, composables, explicit imports, lint-enforced layers (PR #10).
