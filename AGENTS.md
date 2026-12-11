# AGENTS.md

Working agreements and running notes for this repository. Humans and coding agents
should read this before making changes, and update it when a decision is made.

- Requirements (source of truth): [Requirements.md](Requirements.md)
- Original exercise text: `Retail_Search_Take_Home_Exercise.docx`
- Deliverable documentation: [README.md](README.md)

## Project summary

Retail product search proof of concept over a synthetic catalog of 50,000 auto-part
SKUs. Evaluation weights functionality, search relevance, architecture, code quality
and reasoning, not the number of optional features.

## Git workflow

- **Atomic commits.** Each commit is one logical change that builds and passes tests
  on its own. Do not mix unrelated changes, and do not leave a commit that only
  "fixes the previous one" unless the previous one is already pushed.
- **Amend to correct.** While iterating on a change, amend the commit instead of
  stacking fix-up commits. A distinct change gets a new commit.
- **Never amend or rebase pushed commits.** Once a commit has been pushed, it is
  final. Correct it with a new commit.
- **Branches.** `main` holds the baseline docs. Work happens on feature branches
  (current: `feature/search-poc`), never directly on `main`.
- **Clean tree before switching branches.** Never discard uncommitted changes you did
  not make.
- **No remote writes by agents.** Agents do not push, create remote branches, or run
  any write command against a remote. The owner pushes.
- **Commit messages.** A short imperative subject line; add a body when the reason is
  not obvious. Agent-made commits end with the co-author trailer the tooling provides.

## Data rules

- All catalog data is synthetic. No real retailer data, names, part numbers, code or
  documents (the exercise forbids proprietary data).
- Part manufacturers, part numbers and fitment are invented.
- The vehicle set and the category tree are fixed, committed resource files.
- The dataset is generated once by code in this repository, and the output is
  committed. A test regenerates the data and compares it with the committed files.
- Generation is deterministic: fixed seed, no random UUIDs, no `now()` timestamps,
  no reliance on hash iteration order.

## Decisions so far

| Decision | Choice | Notes |
|---|---|---|
| Front end | Vue 3 with Nuxt, SPA mode (`ssr: false`) | Exercise allows any modern framework |
| API | Spring Boot, JPA/Hibernate | |
| Search engine | Elasticsearch (pinned version, security off locally) | OpenSearch only as a fallback |
| System of record | Postgres in Docker Compose, schema via Flyway | H2 file mode considered and set aside |
| Search pattern | Search returns ids, then hydrate from Postgres in one batched query | Preserve search order, skip missing rows |
| Index deploys | Versioned indices behind an alias | Same indexer used for seeding and reindexing |
| Setup | Docker is the only prerequisite; one command starts everything | Document `vm.max_map_count` for Linux and WSL2 |
| Seed data | Generator in repo, run once, output committed (gzipped CSV or JSONL) | Not a database dump or Elasticsearch snapshot |
| Priority | Relevance over feature count | Build an evaluation query set with expected top results |
| Stretch | Hybrid or vector search | Only after lexical search is measured |

## Repository layout

- `Frontend/` Vue 3 / Nuxt app
- `API/` Spring Boot app
- `DataSources/Postgres/` migrations and seed data
- `DataSources/Elasticsearch/` index settings, mappings, synonyms

## Open questions

- Where do the seed data generator and its resource files (vehicles, categories) live?

- Which vehicle makes, models and year range go in the fixed vehicle set?
- What does the fixed category tree contain (top-level, mid-level, depth)?
- Is the build done live in the interview, or beforehand and demonstrated?
- Is hybrid or vector search in scope?
- Official Elasticsearch Java client or Spring Data Elasticsearch? (Leaning: official client.)

## Log

Add one line per notable change or decision, newest last.

- 2026-12-11: Repository created; requirements, README skeleton and this file added.
- 2026-12-11: README updated with the planned architecture, request flow and key decisions.
- 2026-12-11: Added Frontend, API and DataSources (Postgres, Elasticsearch) directories.
