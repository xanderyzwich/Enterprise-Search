<script setup lang="ts">
// The top bar is the one of the documentation site (site/_includes/page.njk) and of the author's other
// projects: a status strip, then a shell prompt with the links. Change both or neither.
const HOME_URL = 'https://coreydmccarty.dev/'
const REPOSITORY_URL = 'https://github.com/xanderyzwich/Enterprise-Search'
</script>

<template>
  <div class="min-h-screen bg-background text-foreground">
    <header class="border-b bg-card">
      <div class="border-b border-dashed px-4 py-1.5 text-[0.7rem] tracking-widest text-muted-foreground uppercase">
        <div class="mx-auto flex max-w-6xl items-center justify-between gap-4">
          <span class="max-sm:hidden">~/enterprise-search</span>
          <span class="text-green">
            <span class="mr-1 text-[0.6rem]" aria-hidden="true">&#9679;</span>auto parts, synthetic data
          </span>
        </div>
      </div>
      <div class="mx-auto flex max-w-6xl flex-wrap items-center gap-x-6 gap-y-2 px-4 py-3">
        <p class="font-semibold whitespace-nowrap">
          <a :href="HOME_URL" class="hover:underline" title="Corey McCarty's site"><span class="text-green">corey</span><span class="text-muted-foreground">@</span><span class="text-cyan">mccarty.dev</span></a><span class="text-muted-foreground">:</span><NuxtLink to="/" class="text-primary hover:underline">~/enterprise-search</NuxtLink><span class="text-muted-foreground">$</span>
          <span class="inline-block animate-blink text-primary motion-reduce:animate-none" aria-hidden="true">_</span>
        </p>
        <nav class="flex flex-wrap gap-x-5 gap-y-1 text-sm sm:ml-auto" aria-label="Pages">
          <NuxtLink to="/" class="font-medium text-muted-foreground hover:text-cyan" active-class="font-semibold text-primary"><span class="text-border" aria-hidden="true">--</span>search</NuxtLink>
          <!-- A plain link: /docs is static files served by nginx, not a page of the router. -->
          <a href="/docs/" class="font-medium text-muted-foreground hover:text-cyan"><span class="text-border" aria-hidden="true">--</span>docs</a>
        </nav>
        <nav class="flex gap-4 text-sm" aria-label="Project links">
          <a :href="REPOSITORY_URL" class="text-muted-foreground hover:text-primary" rel="noopener">github<span aria-hidden="true">&nbsp;&#8599;</span></a>
        </nav>
      </div>
    </header>
    <main class="mx-auto max-w-6xl px-4 py-6">
      <NuxtPage />
    </main>
  </div>
</template>
