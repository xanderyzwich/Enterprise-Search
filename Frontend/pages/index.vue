<script setup lang="ts">
import { useCategoryShortcuts } from '~/composables/useCategoryShortcuts'
import { paramsFromRoute, routeQueryFromParams } from '~/utils/search-params'
import type { SearchParams } from '~/utils/search-params'

useHead({ title: 'Parts search' })

const categories = await useCategoryShortcuts()

function search(values: Partial<SearchParams>) {
  return navigateTo({ path: '/search', query: routeQueryFromParams({ ...paramsFromRoute({}), ...values }) })
}
</script>

<template>
  <div class="mx-auto max-w-3xl space-y-8">
    <div class="space-y-2">
      <h1 class="text-3xl font-semibold tracking-tight">
        Find the right part
      </h1>
      <p class="text-muted-foreground">
        Search by part name, part number or brand. Add a vehicle to see only parts that fit it.
      </p>
    </div>

    <Card>
      <CardContent>
        <SearchForm @search="search" />
      </CardContent>
    </Card>

    <section v-if="categories.length" aria-labelledby="browse">
      <h2 id="browse" class="mb-3 text-sm font-semibold">
        Browse by category
      </h2>
      <ul class="flex flex-wrap gap-2">
        <li v-for="category in categories" :key="category.value">
          <Button as-child variant="outline" size="sm">
            <NuxtLink :to="{ path: '/search', query: { category: category.value } }">
              {{ category.value }}
            </NuxtLink>
          </Button>
        </li>
      </ul>
    </section>
  </div>
</template>
