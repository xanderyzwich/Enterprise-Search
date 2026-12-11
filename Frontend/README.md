# Frontend

Single-page search application. Vue 3 with Nuxt 3.21 in SPA mode (`ssr: false`).

Planned tasks:

- Search box with type-ahead and highlighted matches
- Faceted filters (category tree, brand, attributes), sorting and pagination
- Vehicle selector (year, make, model, engine) that filters by fitment

The frontend calls only the API in [API](../API/README.md). It never contacts
Elasticsearch.

## How the frontend reaches the API

The browser calls only `/api/...`. A proxy removes the `/api` prefix and sends the request
to the API. For example, `/api/actuator/health` becomes `/actuator/health`.

- Development: the Nuxt dev server is the proxy (`nitro.devProxy` in `nuxt.config.ts`,
  target `API_URL`).
- Container: nginx is the proxy.

The build holds no API address. No CORS set-up is necessary.

## Run locally with watch

Start the data stores and the API first. From the repository root:

```bash
./run.sh --dev
API/dev.sh
Frontend/dev.sh
```

Do not use `./run.sh` without `--dev` at the same time. It starts a frontend container on
the same port.

`Frontend/dev.sh` does these tasks:

- It reads the config file (`CONFIG_FILE`, default `config/local.env`).
- It installs the dependencies on the first run.
- It proxies `/api` to `http://localhost:$API_PORT`.
- It serves the app on `FRONTEND_PORT` (default 3000) with hot reload.

Node 20.19 or newer, or Node 22.12 or newer, is necessary.

## Run as a container

```bash
Frontend/start.sh   # builds the image, starts nginx, waits until healthy
Frontend/stop.sh
```

The [Dockerfile](Dockerfile) builds the static app with `nuxt generate` in a Node 22 image.
It serves the app with `nginx:alpine`.

- nginx sends `/api/` requests to the API. The address is `API_UPSTREAM` (default
  `http://api:8080`). nginx reads it when the container starts, so the image holds no
  address.
- nginx sends unknown paths to `index.html`, so client-side routes work.

Open http://localhost:3000 (`FRONTEND_PORT`).

## Lint

```bash
cd Frontend
npm run lint        # ESLint (Nuxt, Vue, TypeScript), then Stylelint (CSS in .css and .vue files)
npm run lint:fix    # apply the automatic fixes
```

Run lint before you commit frontend changes.

- ESLint uses the configuration from `@nuxt/eslint` (`eslint.config.mjs`).
- Stylelint extends `stylelint-config-standard` and `stylelint-config-recommended-vue`
  (`.stylelintrc.json`).
- The project uses ESLint 9 and Stylelint 17. ESLint 10 and Stylelint 18 need a newer
  Node than 22.12.

On Node 22.12, npm shows an engine warning for `eslint-visitor-keys`, and ESLint shows an
"ExperimentalWarning". These messages do not affect the result.

## Version note

Nuxt 3.21 runs on Node 22.12. Nuxt 4.7 needs Node 22.22.3 or newer. To upgrade Nuxt,
upgrade Node first.

Status: the frontend runs in watch mode and as a container. It shows a placeholder page
that checks if the API answers through the proxy. It has no search screen yet. ESLint and
Stylelint are set up.
