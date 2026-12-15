# syntax=docker/dockerfile:1

# The build context is the repository root (see compose.yaml), because the documentation site is
# built from the markdown files of every folder. The root .dockerignore limits what is sent.

# Build stage: generate the static single-page app.
FROM node:22 AS build
WORKDIR /build
COPY Frontend/package.json Frontend/package-lock.json ./
# Scripts are skipped here: the postinstall step needs the project files.
RUN npm ci --ignore-scripts --no-audit --no-fund
COPY Frontend/ .
RUN npx nuxt generate

# Docs stage: build the /docs pages from the repository's markdown files.
FROM node:22 AS docs
WORKDIR /repo/site
COPY site/package.json site/package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY . /repo
RUN npm run build

# Run stage: nginx serves the app and the docs, and forwards /api to the API. The API address is
# read when the container starts (API_UPSTREAM), so the image holds no address.
FROM nginx:alpine
COPY Frontend/nginx.conf.template /etc/nginx/templates/default.conf.template
COPY --from=build /build/.output/public /usr/share/nginx/html
COPY --from=docs /repo/site/_site /usr/share/nginx/html/docs
ENV API_UPSTREAM=http://api:8080
EXPOSE 80
