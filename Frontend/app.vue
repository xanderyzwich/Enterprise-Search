<template>
  <div class="min-h-screen bg-background text-foreground">
    <header class="border-b">
      <div class="mx-auto flex max-w-6xl items-baseline gap-3 px-4 py-3">
        <NuxtLink to="/" class="text-lg font-semibold">
          Enterprise Search
        </NuxtLink>
        <span class="text-sm text-muted-foreground">Auto parts for this store</span>
      </div>
    </header>
    <main class="mx-auto max-w-6xl px-4 py-6">
      <NuxtPage />
    </main>
  </div>
</template>
