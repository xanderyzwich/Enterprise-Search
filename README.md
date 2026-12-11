# Enterprise Retail Search POC

A proof-of-concept product search over a synthetic catalog of 50,000 unique SKUs
(auto parts). See [Requirements.md](Requirements.md) for the exercise requirements.

> Status: skeleton. Sections marked _TODO_ are filled in as the project is built.

All data is synthetic. No real company data, names or part numbers are used.

## Setup instructions

_TODO: prerequisites, one-command start, seeding, running tests._

```bash
# Example shape (to be confirmed):
# docker compose up
```

- Prerequisites: _TODO_
- Start everything: _TODO_
- Seed the catalog: _TODO_
- Run tests: _TODO_
- Configuration (environment variables): _TODO_

## Architecture

_TODO: diagram and a few lines per tier._

| Tier | Technology | Responsibility |
|---|---|---|
| Front end | _TODO_ | Search UI, results, filters |
| Middleware | _TODO_ | REST API: accepts search requests, queries the back end, returns results |
| Search index | _TODO_ | Full-text search, facets, suggestions |
| Database | _TODO_ | System of record for SKU data |

Request flow: _TODO_

## Sample queries

_TODO: queries that demonstrate relevance, with what each should show._

| Query | What it demonstrates | Expected top result |
|---|---|---|
| _TODO_ | _TODO_ | _TODO_ |

## Key technical decisions

_TODO: one short entry per decision, with the alternative considered and why._

- Search engine: _TODO_
- Index versus system of record: _TODO_
- Relevance tuning: _TODO_
- Data generation: _TODO_

## Trade-offs and what was cut

_TODO_

## Search relevance evaluation

_TODO: how relevance was measured (query set, expected results, rank reported)._

## Moving to Google Cloud (optional)

_TODO_
