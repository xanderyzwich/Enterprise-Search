# syntax=docker/dockerfile:1

# Build stage: generate the static single-page app.
FROM node:22 AS build
WORKDIR /build
COPY package.json package-lock.json ./
# Scripts are skipped here: the postinstall step needs the project files.
RUN npm ci --ignore-scripts --no-audit --no-fund
COPY . .
RUN npx nuxt generate

# Run stage: nginx serves the app and forwards /api to the API. The API address is
# read when the container starts (API_UPSTREAM), so the image holds no address.
FROM nginx:alpine
COPY nginx.conf.template /etc/nginx/templates/default.conf.template
COPY --from=build /build/.output/public /usr/share/nginx/html
ENV API_UPSTREAM=http://api:8080
EXPOSE 80
