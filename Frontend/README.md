# Frontend

Single-page search application: Vue 3 with Nuxt 3.21 in SPA mode (`ssr: false`).

Planned responsibilities:

- Search box with type-ahead and highlighted matches
- Faceted filters (category tree, brand, attributes), sorting and pagination
- Vehicle selector (year, make, model, engine) that filters by fitment
- Talks only to the API in [../API](../API), never to Elasticsearch directly

## How it reaches the API

The browser only calls `/api/...`. The `/api` prefix is removed before the request reaches
the API, so `/api/actuator/health` becomes `/actuator/health`. In development Nuxt's dev
server does the proxying (`nitro.devProxy` in `nuxt.config.ts`, target `API_URL`); when
deployed, nginx will do the same. Either way the front end has no API address baked in
and needs no CORS setup.

## Version note

Nuxt 3.21 was chosen because it matches the Nuxt version used elsewhere and runs on the
installed Node (22.12). Current Nuxt 4.7 requires Node 22.22.3 or newer. Upgrading later
means moving Node first.

Status: scaffolded with a placeholder page showing whether the API answers through the
proxy (run it with `npx nuxt dev`). No search UI yet. Linting is not configured yet.
