# CI and checks

The checks that run before a change reaches `main`: a hook on the developer's machine, and three GitHub Actions
workflows on every pull request. All of them keep the code, the OpenAPI file and the frontend types in step.

## The pre-commit hook

Turn the hooks on once per clone:

```bash
git config core.hooksPath .githooks
```

The hook `.githooks/pre-commit` runs when a commit touches the API code or the generated files. It runs
`./sync-api-types.sh`, which regenerates `API/openapi.json` and `Frontend/types/api.generated.ts`, and adds both to
the same commit. If nothing changed, it does nothing. If the description cannot be built, the commit is blocked.
`--no-verify` skips it, and CI then fails on a stale file.

## The workflows

| Workflow | Runs when | What it runs |
|---|---|---|
| `API` | The API, the migrations, the seed data or the workflow change | `./mvnw verify`. The tests start PostgreSQL and Elasticsearch with Testcontainers. |
| `Frontend` | The frontend or the workflow changes | `npm run lint`, `npm run typecheck`, `npm test` |
| `API contract` | Every pull request, and every push to `main` | Two checks, below |
| `Site` | Markdown, `site/` or the workflow changes | Builds the documentation site. On a push to `main` it also deploys it to GitHub Pages. |

Each workflow also runs on a push to `main`, with the same filters. A new commit on a branch cancels the older run of that branch.

## The contract checks

The workflow `API contract` has two separate checks, and neither has a path filter:

1. **OpenAPI description is up to date.** It runs `OpenApiSpecTests`, which compares `API/openapi.json` with what the
   controllers produce. It needs no containers.
2. **Frontend types are up to date.** It regenerates `Frontend/types/api.generated.ts` from `API/openapi.json` and fails
   if the committed file differs.

If a check fails, run `./sync-api-types.sh` in the repository root and commit the result.

The path filter is missing on purpose. A required check must report on every pull request. With a filter, a pull
request that did not touch the paths would wait for it forever. Make both checks required in the branch protection
of `main`.

## The Maven download

The Maven wrapper downloads Maven from Maven Central and does not retry. A short network failure failed the checks
twice, so both workflows fetch Maven first, up to three times, with a pause. The build and the tests are never
retried, so a flaky or failing test still shows.

## The documentation site

The workflow `Site` builds the pages with the same page list and fails if a listed file is missing. On a pull request
it stops there. On a push to `main` it also publishes the pages to GitHub Pages, at `/<repository name>/`, without the
link to the search (see [About this site](../site/README.md)). The pages have no tests. The setting Pages > Source must
be "GitHub Actions", and only the owner can set it.

## What CI does not run

- **The browser tests.** CI does not start the whole system. Run `./test-all.sh` before you push. See
  [Testing](testing.md).
- **Anything with the remote.** The owner makes every push, pull request and merge. The agent that helped build the
  project makes none. See [AGENTS.md](../AGENTS.md).
