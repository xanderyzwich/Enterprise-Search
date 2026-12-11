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
deployed, nginx does the same. Either way the front end has no API address baked in
and needs no CORS setup.

## Run locally with watch

Start the data stores and the API first (`./run.sh`, or `./run.sh --dev` plus
`API/dev.sh`), then, from the repository root:

```bash
Frontend/dev.sh
```

It reads the config file (`CONFIG_FILE`, default `config/local.env`), installs
dependencies on first run, proxies `/api` to `http://localhost:$API_PORT`, and serves on
`FRONTEND_PORT` (default 3000) with hot reload. Needs Node 20.19+ or 22.12+.

## Run as a container

```bash
Frontend/start.sh   # builds the image, starts nginx, waits until healthy
Frontend/stop.sh
```

The [Dockerfile](Dockerfile) builds the static app with `nuxt generate` in a Node 22
image and serves it from `nginx:alpine`. nginx forwards `/api/` to the API
(`API_UPSTREAM`, default `http://api:8080`, read when the container starts, so the image
holds no address) and sends unknown paths to `index.html` so client-side routes work.
Open http://localhost:3000 (`FRONTEND_PORT`).

## Version note

Nuxt 3.21 was chosen because it matches the Nuxt version used elsewhere and runs on the
installed Node (22.12). Current Nuxt 4.7 requires Node 22.22.3 or newer. Upgrading later
means moving Node first.

Status: scaffolded, runs with watch and as a container, with a placeholder page showing
whether the API answers through the proxy. No search UI yet. Linting is not configured yet.
