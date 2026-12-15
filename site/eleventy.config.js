// Builds the /docs section from the markdown that already lives in the repository. Nothing is
// written by hand for the site: the files listed in PAGES are copied into _content/ with their
// links rewritten, then rendered. The result is plain static files, which nginx serves under /docs/.
//
// A file that is in PAGES but missing fails the build, so a rename cannot silently drop a page.
import { execFileSync } from "node:child_process";
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import markdownItAnchor from "markdown-it-anchor";
import markdownItTaskLists from "markdown-it-task-lists";

const SITE = path.dirname(fileURLToPath(import.meta.url));
const REPO_ROOT = path.resolve(SITE, "..");
const REPOSITORY = "https://github.com/xanderyzwich/Enterprise-Search";
const BRANCH = "main";
// Where the pages are served. The image serves them under /docs/. On GitHub Pages they are at the root of the
// project address (/<repository name>/), so the workflow sets DOCS_BASE.
const PATH_PREFIX = `/${(process.env.DOCS_BASE || "/docs/").replace(/^\/+|\/+$/g, "")}/`;
// "local": the build in the image, next to the app (the bar links to the search). "public": the build for GitHub Pages,
// where there is no app.
const MODE = process.env.DOCS_MODE === "public" ? "public" : "local";

// Repository file -> address on the site, in navigation order. `group` is the heading in the side
// list. `title` is the page title and the nav label; it is not read from the file, because a few
// files have a heading that is poor as a title.
const PAGES = [
  { source: "README.md", url: "/", title: "Enterprise Retail Search", label: "Home", group: "Overview" },
  { source: "docs/architecture.md", url: "/architecture/", title: "Architecture", group: "Overview" },
  { source: "Requirements.md", url: "/requirements/", title: "Requirements", group: "Overview" },
  { source: "docs/decisions.md", url: "/decisions/", title: "Key decisions", group: "Overview" },
  { source: "AGENTS.md", url: "/AGENTS/", title: "AGENTS.md", group: "Overview" },
  { source: "API/README.md", url: "/api/", title: "API", group: "Components" },
  { source: "API/docs/code-structure.md", url: "/api/code-structure/", title: "API code structure", group: "Components" },
  { source: "Frontend/README.md", url: "/frontend/", title: "Frontend", group: "Components" },
  { source: "Frontend/docs/code-structure.md", url: "/frontend/code-structure/", title: "Frontend code structure", group: "Components" },
  { source: "DataSources/README.md", url: "/data-stores/", title: "Data stores", group: "Components" },
  { source: "DataSources/Postgres/README.md", url: "/data-stores/postgres/", title: "PostgreSQL", group: "Components" },
  { source: "DataSources/Elasticsearch/README.md", url: "/data-stores/elasticsearch/", title: "Elasticsearch", group: "Components" },
  { source: "docs/data-rules.md", url: "/data/rules/", title: "Data rules", group: "Data" },
  { source: "API/src/main/resources/seed/README.md", url: "/data/seed/", title: "Seed data", group: "Data" },
  { source: "config/README.md", url: "/configuration/", title: "Configuration", group: "Project" },
  { source: "docs/testing.md", url: "/testing/", title: "Testing", group: "Project" },
  { source: "docs/ci.md", url: "/ci/", title: "CI and checks", group: "Project" },
  { source: "site/README.md", url: "/site/", title: "About this site", group: "Project" },
  { source: "CHANGELOG.md", url: "/changelog/", title: "Changelog", group: "Project", changelog: true },
  { source: "BACKLOG.md", url: "/backlog/", title: "Backlog", group: "Project" },
];

// A link to one of these folders goes to the page that describes it.
const FOLDER_PAGES = {
  API: "API/README.md",
  Frontend: "Frontend/README.md",
  DataSources: "DataSources/README.md",
  "DataSources/Postgres": "DataSources/Postgres/README.md",
  "DataSources/Elasticsearch": "DataSources/Elasticsearch/README.md",
  config: "config/README.md",
  docs: "docs/architecture.md",
};

const FILES_WITHOUT_EXTENSION = new Set(["Dockerfile", ".editorconfig"]);

const pageBySource = new Map(PAGES.map((page) => [page.source, page]));
const siteUrl = (url) => PATH_PREFIX.replace(/\/$/, "") + url;
const githubUrl = (repoPath) => {
  const last = repoPath.split("/").pop();
  // A name with no extension is a folder (".githooks", "migrations"), except these files.
  const isFolder = !/.\./.test(last) && !FILES_WITHOUT_EXTENSION.has(last);
  return `${REPOSITORY}/${isFolder ? "tree" : "blob"}/${BRANCH}/${repoPath}`;
};

const fallbackLinks = new Set();

// Points a relative link at the matching page, or at the file on GitHub when it is not a page.
// Links inside code fences are left alone.
function rewriteLinks(markdown, source) {
  let inFence = false;
  return markdown
    .split("\n")
    .map((line) => {
      if (/^\s*```/.test(line)) inFence = !inFence;
      if (inFence) return line;
      return line.replace(/\]\(([^)\s]+)\)/g, (whole, target) => {
        if (/^([a-z][a-z0-9+.-]*:|#|\/)/i.test(target)) return whole;
        const [file, anchor] = target.split("#");
        const resolved = path.posix.normalize(path.posix.join(path.posix.dirname(source), file)).replace(/\/$/, "");
        const page = pageBySource.get(resolved) ?? pageBySource.get(FOLDER_PAGES[resolved]);
        const address = page ? siteUrl(page.url) : githubUrl(resolved);
        if (!page) fallbackLinks.add(`${source}: ${target} -> ${address}`);
        return `](${address}${anchor ? "#" + anchor : ""})`;
      });
    })
    .join("\n");
}

const escapeHtml = (text) => text.replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;");
// Code spans and links, the only markdown a changelog title may hold.
const inlineCode = (text) =>
  escapeHtml(text)
    .replace(/`([^`]+)`/g, "<code>$1</code>")
    .replace(/\[([^\]]+)\]\(([^)]+)\)/g, '<a href="$2">$1</a>');

// CHANGELOG.md is a plain list, newest last, so that adding an entry is one appended line. The
// page shows it newest first, with the date and a short title on each line and the rest folded.
function changelogView(markdown) {
  const lines = markdown.split("\n");
  const first = lines.findIndex((line) => /^- \d+\.\d+\.\d+ \(\d{4}-\d{2}-\d{2}\): /.test(line));
  const intro = lines.slice(0, first).join("\n").trimEnd();
  const entries = [];
  for (const line of lines.slice(first)) {
    if (/^- \d+\.\d+\.\d+ \(\d{4}-\d{2}-\d{2}\): /.test(line)) entries.push([line.slice(2)]);
    else entries[entries.length - 1].push(line.replace(/^ {2}/, ""));
  }
  let lastMajor = null;
  const rendered = entries.reverse().map((entry) => {
    const text = entry.join("\n").trim();
    const [, version, date, rest] = text.match(/^(\d+\.\d+\.\d+) \((\d{4}-\d{2}-\d{2})\): ([\s\S]*)$/);
    const branch = rest.match(/\(branch `([^`]+)`[^)]*\)/)?.[1];
    // The title is the first sentence, without the branch note.
    const sentenceEnd = rest.search(/\.(\s|$)/);
    const firstSentence = (sentenceEnd === -1 ? rest : rest.slice(0, sentenceEnd)).replace(/\s*\n\s*/g, " ");
    let title = firstSentence.replace(/\s*\(branch `[^`]+`[^)]*\)/, "").trim();
    let body = sentenceEnd === -1 ? "" : rest.slice(sentenceEnd + 1).trim();
    if (title.length > 90) {
      body = rest;
      title = title.slice(0, 85).replace(/\s+\S*$/, "") + "…";
    }
    const tag = branch ? ` <span class="tag">${escapeHtml(branch)}</span>` : "";
    const head = `<span class="version">${version}</span><time>${date}</time> ${inlineCode(title)}${tag}`;
    // A heading starts each major version (the file has no headings, the versions are in the lines).
    const major = version.split(".")[0];
    const heading = major === lastMajor ? "" : `## Version ${major}\n\n`;
    lastMajor = major;
    return heading + (body
      ? `<details class="entry">\n<summary>${head}</summary>\n\n${body}\n\n</details>`
      : `<div class="entry"><p class="entry-head">${head}</p></div>`);
  });
  return `${intro}\n\nThe page shows the entries newest first (the file lists them newest last), under their major version. Open an entry for the detail.\n\n${rendered.join("\n\n")}\n`;
}

function prepareContent() {
  const content = path.join(SITE, "_content");
  fs.rmSync(content, { recursive: true, force: true });
  fs.mkdirSync(content);
  PAGES.forEach((page, index) => {
    const file = path.join(REPO_ROOT, page.source);
    if (!fs.existsSync(file)) throw new Error(`docs site: ${page.source} is in PAGES but does not exist`);
    let markdown = rewriteLinks(fs.readFileSync(file, "utf8"), page.source);
    if (page.changelog) markdown = changelogView(markdown);
    const previous = PAGES[index - 1];
    const next = PAGES[index + 1];
    const frontMatter = [
      "---",
      `title: ${JSON.stringify(page.title)}`,
      `permalink: ${JSON.stringify(page.url)}`,
      "layout: page.njk",
      `source: ${JSON.stringify(page.source)}`,
      `sourceUrl: ${JSON.stringify(githubUrl(page.source))}`,
      previous ? `previous: { title: ${JSON.stringify(previous.title)}, url: ${JSON.stringify(previous.url)} }` : "",
      next ? `next: { title: ${JSON.stringify(next.title)}, url: ${JSON.stringify(next.url)} }` : "",
      "---",
      "",
    ].filter((line) => line !== "").join("\n");
    fs.writeFileSync(path.join(content, page.source.replace(/\//g, "__")), frontMatter + "\n" + markdown);
  });
}

// The side list: the pages, under their group headings.
function navigation() {
  const groups = [];
  for (const page of PAGES) {
    let group = groups.find((g) => g.name === page.group);
    if (!group) groups.push((group = { name: page.group, items: [] }));
    group.items.push({ title: page.label ?? page.title, url: page.url });
  }
  return groups;
}

// Tailwind reads the layout for the classes in use and writes one stylesheet.
function buildStyles() {
  execFileSync("npx", ["@tailwindcss/cli", "-i", "styles/site.css", "-o", "_site/assets/site.css", "--minify"], {
    cwd: SITE,
    stdio: ["ignore", "ignore", "inherit"],
  });
}

function reportFallbackLinks() {
  if (fallbackLinks.size === 0) return;
  console.log(`[docs] ${fallbackLinks.size} links to files that are not pages go to GitHub:`);
  for (const link of [...fallbackLinks].sort()) console.log(`  ${link}`);
}

export default function (eleventyConfig) {
  prepareContent();
  eleventyConfig.on("eleventy.after", buildStyles);
  eleventyConfig.on("eleventy.after", reportFallbackLinks);
  eleventyConfig.addWatchTarget("./styles/");
  eleventyConfig.addGlobalData("navigation", navigation());
  eleventyConfig.addGlobalData("repository", REPOSITORY);
  eleventyConfig.addGlobalData("mode", MODE);
  // The author's site, linked from the top bar.
  eleventyConfig.addGlobalData("home", "https://coreydmccarty.dev/");
  // The font is copied from the package too: the docs make no request to another site.
  for (const weight of [400, 500, 600, 700]) {
    const file = `ibm-plex-mono-latin-${weight}-normal.woff2`;
    eleventyConfig.addPassthroughCopy({ [`node_modules/@fontsource/ibm-plex-mono/files/${file}`]: `assets/fonts/${file}` });
  }
  // Mermaid is copied from the package, so the diagrams need no network.
  eleventyConfig.addPassthroughCopy({ "node_modules/mermaid/dist/mermaid.min.js": "assets/mermaid.min.js" });
  // _content is generated and gitignored, but must still be read.
  eleventyConfig.setUseGitIgnore(false);
  eleventyConfig.ignores.add("node_modules/**");

  eleventyConfig.amendLibrary("md", (md) => {
    // "- [ ] item" becomes a checkbox (read only), as on GitHub.
    md.use(markdownItTaskLists);
    md.use(markdownItAnchor, {
      // The same ids as GitHub, so a link such as "README.md#aliases" works on both.
      slugify: (text) => text.trim().toLowerCase().replace(/[^\w\- ]+/g, "").replace(/ /g, "-"),
      permalink: markdownItAnchor.permalink.headerLink(),
    });
    // A ```mermaid block becomes a diagram in the browser. The text stays escaped until then.
    const fence = md.renderer.rules.fence;
    md.renderer.rules.fence = (tokens, idx, options, env, self) =>
      tokens[idx].info.trim() === "mermaid"
        ? `<pre class="mermaid">${md.utils.escapeHtml(tokens[idx].content)}</pre>\n`
        : fence(tokens, idx, options, env, self);
    // A wide table scrolls on its own instead of widening the page.
    md.renderer.rules.table_open = () => '<div class="table-wrap"><table>\n';
    md.renderer.rules.table_close = () => "</table></div>\n";
  });

  return {
    dir: { input: "_content", includes: "../_includes", output: "_site" },
    pathPrefix: PATH_PREFIX,
    templateFormats: ["md"],
    // The docs contain shell, SQL and JSON, never template syntax.
    markdownTemplateEngine: false,
  };
}
