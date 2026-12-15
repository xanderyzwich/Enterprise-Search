# Documentation site

The markdown files of this repository are published as web pages at `/docs/` of the frontend. The **Docs** link in the
header of the app opens them. The pages are built from the files, so there is nothing to keep in step. The site is not
part of the product, but it is part of what is delivered.

## How it works

- `eleventy.config.js` has the list of pages (`PAGES`): the file, the address, the title and the group in the side list.
- The build copies each file to `_content/` (not committed) with front matter, and points its relative links at the
  matching page. A link to a file that is not a page (code, scripts, config) goes to the file on GitHub. The build
  prints the list of those links.
- A file in `PAGES` that does not exist fails the build, so a rename cannot drop a page without notice.
- `CHANGELOG.md` is shown newest first, with a heading for each major version and each entry folded. The file itself
  stays plain and lists the entries newest last.
- ```` ```mermaid ```` blocks are drawn in the browser. The script is copied from the npm package, so the pages make
  no request to another site. The fonts are copied the same way.
- Tailwind builds one stylesheet from `styles/site.css`. The colours are the tokens of the app (see below).

## Run it

In the whole system, nginx in the frontend container serves the pages. The image builds them in its own stage, from the
repository root, so no step is needed. To edit the site with reload, run it on its own port:

```bash
cd site && npm install && npm run serve   # http://localhost:3001/docs/
```

`npm run build` writes the pages to `_site/`. `DOCS_BASE` and `DOCS_MODE` change the address and the top bar (see below). `nuxt dev` does not serve `/docs/`.

## Publish to GitHub Pages

The workflow `.github/workflows/site.yml` builds the site on every pull request that changes markdown, `site/` or the
workflow. A pull request only builds it, so a file that is missing from `PAGES` fails the check. A push to `main`
also deploys the result to GitHub Pages.

- **Once per repository:** in the settings, set Pages > Source to "GitHub Actions". The workflow cannot do that.
- **The address** is `/<repository name>/` under the owner's Pages address (`/Enterprise-Search/` for this
  repository), not `/docs/`. The workflow sets `DOCS_BASE` to it. Every link, the stylesheet, the fonts and the
  diagram script follow it. The path is the name of the repository: renaming the repository changes it.
- **`DOCS_MODE=public`** is set too. In this mode the top bar has no link to the search, because there is no app
  on Pages. In the image (`local`, the default) the link is there.

To see the public build on your machine, serve the output under the prefix:

```bash
cd site && DOCS_BASE=/Enterprise-Search/ DOCS_MODE=public npm run build
mkdir -p /tmp/pages && ln -sfn "$PWD/_site" /tmp/pages/Enterprise-Search
python3 -m http.server 3002 -d /tmp/pages   # then open http://localhost:3002/Enterprise-Search/
```

## Add a page

1. Write the markdown file where it belongs (a folder README, or a file in `docs/`).
2. Add one entry to `PAGES` in `eleventy.config.js`. The order of the list is the order of the side list and of the
   previous and next links.
3. Link to it with a normal relative link. The site rewrites the link, and GitHub opens the file.

## Style

The app and the docs share one theme: an amber terminal look with the IBM Plex Mono font. The colours are written
twice, in `Frontend/assets/css/tailwind.css` and `styles/site.css`. Change both or neither.

The top bar is shared too: a status strip, then a shell prompt (`corey@mccarty.dev:~/enterprise-search$`) with the
links, like the author's other projects. It is written twice, in `_includes/page.njk` and in `Frontend/app.vue`. The
docs also have a footer with the source, issue and edit links. The theme file of the author's own site is not loaded:
the tokens are copied, so the pages need no network.

## Tests

There are none, on purpose. The site is not part of the product. A broken link shows as a link to GitHub, not as a
failed build. The [architecture overview](../docs/architecture.md#the-documentation-site) says how nginx and the image
serve it.
