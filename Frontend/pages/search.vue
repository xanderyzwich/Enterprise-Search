<script setup lang="ts">
import type { Problem, SearchItem, SearchResponse } from '~/types/api'
import { toggled } from '~/utils/filters'
import { brandTypeLabel } from '~/utils/format'
import {
  PAGE_SIZE,
  PRICE_BUCKETS,
  SORTS,
  apiQueryFromParams,
  paramsFromRoute,
  routeQueryFromParams,
} from '~/utils/search-params'
import type { SearchParams } from '~/utils/search-params'
import { vehicleLabel } from '~/utils/vehicle'
import { X } from 'lucide-vue-next'
import type { FetchError } from 'ofetch'

const route = useRoute()
const router = useRouter()

// The URL is the state: back, refresh and a copied link all work.
const params = computed(() => paramsFromRoute(route.query))
const vehicle = computed(() => vehicleLabel(params.value))

const { data, error, status, refresh } = await useFetch<SearchResponse, FetchError<Problem>>('/api/search', {
  query: computed(() => apiQueryFromParams(params.value)),
  key: 'search',
})

useHead({ title: computed(() => (params.value.q ? `${params.value.q} - Parts search` : 'Parts search')) })

const totalPages = computed(() => Math.max(1, Math.ceil((data.value?.total ?? 0) / PAGE_SIZE)))
const loading = computed(() => status.value === 'pending')
const problem = computed(() => error.value?.data)
const canRetry = computed(() => problem.value?.retryable === true || !error.value?.statusCode)

/** Changes some parameters. A new search or filter starts again on page 1. */
function update(patch: Partial<SearchParams>) {
  const next = { ...params.value, ...patch }
  if (!('page' in patch)) next.page = 1
  return router.push({ path: '/search', query: routeQueryFromParams(next) })
}

function newSearch(values: Partial<SearchParams>) {
  // A new search keeps nothing but what the form holds.
  return router.push({ path: '/search', query: routeQueryFromParams({ ...paramsFromRoute({}), ...values }) })
}

const chips = computed(() => [
  ...params.value.category.map(value => ({ label: value, remove: () => update({ category: toggled(params.value.category, value) }) })),
  ...params.value.brand.map(value => ({ label: value, remove: () => update({ brand: toggled(params.value.brand, value) }) })),
  ...params.value.brandType.map(value => ({ label: brandTypeLabel(value), remove: () => update({ brandType: toggled(params.value.brandType, value) }) })),
  ...(params.value.price ? [{ label: PRICE_BUCKETS.find(b => b.key === params.value.price)?.label ?? '', remove: () => update({ price: '' }) }] : []),
])

const warehousePart = ref<SearchItem | null>(null)
</script>

<template>
  <div class="space-y-6">
    <Card>
      <CardContent>
        <SearchForm :initial="params" @search="newSearch" />
      </CardContent>
    </Card>

    <Alert v-if="error" variant="destructive">
      <AlertTitle>{{ problem?.title ?? 'Search failed' }}</AlertTitle>
      <AlertDescription>
        <p>{{ problem?.detail ?? 'Something went wrong. Try again.' }}</p>
        <Button v-if="canRetry" type="button" variant="outline" size="sm" class="mt-2" @click="refresh()">
          Try again
        </Button>
      </AlertDescription>
    </Alert>

    <div v-else class="grid gap-8 lg:grid-cols-[16rem_1fr]">
      <aside aria-label="Filters">
        <FilterPanel v-if="data" :facets="data.facets" :params="params" @update="update" />
        <div v-else class="space-y-3">
          <Skeleton v-for="n in 3" :key="n" class="h-24 w-full" />
        </div>
      </aside>

      <section aria-labelledby="results-title" class="min-w-0 space-y-4">
        <div class="flex flex-wrap items-end justify-between gap-3">
          <h1 id="results-title" class="text-xl font-semibold" aria-live="polite">
            <template v-if="data">
              {{ data.total.toLocaleString('en-US') }} {{ data.total === 1 ? 'part' : 'parts' }}
              <span v-if="vehicle" class="font-normal text-muted-foreground"> for your {{ vehicle }}</span>
            </template>
            <template v-else>
              Searching
            </template>
          </h1>
          <div class="flex items-center gap-2">
            <Label for="sort" class="text-sm">Sort by</Label>
            <NativeSelect
              id="sort"
              :model-value="params.sort"
              @update:model-value="update({ sort: String($event) })"
            >
              <NativeSelectOption v-for="sort in SORTS" :key="sort.value" :value="sort.value">
                {{ sort.label }}
              </NativeSelectOption>
            </NativeSelect>
          </div>
        </div>

        <ul v-if="chips.length" class="flex flex-wrap items-center gap-2" aria-label="Chosen filters">
          <li v-for="chip in chips" :key="chip.label">
            <Badge variant="secondary" class="gap-1 pr-1">
              {{ chip.label }}
              <button
                type="button"
                class="rounded-full p-0.5 hover:bg-foreground/10"
                :aria-label="`Remove filter ${chip.label}`"
                @click="chip.remove()"
              >
                <X class="size-3" aria-hidden="true" />
              </button>
            </Badge>
          </li>
          <li>
            <Button
              type="button"
              variant="link"
              size="sm"
              @click="update({ category: [], brand: [], brandType: [], price: '' })"
            >
              Clear all
            </Button>
          </li>
        </ul>

        <!-- One container for whatever the results area shows (loading, none found, or the cards).
             Tests look for it by data-testid. -->
        <div data-testid="search-results" :aria-busy="loading">
          <div v-if="!data" class="space-y-4">
            <Skeleton v-for="n in 4" :key="n" class="h-36 w-full" />
          </div>

          <Alert v-else-if="data.items.length === 0">
            <AlertTitle>No parts found</AlertTitle>
            <AlertDescription>
              <p>Nothing matches this search. Try fewer words, or loosen what limits it.</p>
              <div class="mt-2 flex flex-wrap gap-2">
                <Button
                  v-if="chips.length"
                  type="button"
                  variant="outline"
                  size="sm"
                  @click="update({ category: [], brand: [], brandType: [], price: '' })"
                >
                  Clear filters
                </Button>
                <Button
                  v-if="vehicle"
                  type="button"
                  variant="outline"
                  size="sm"
                  @click="update({ make: '', model: '', year: '', engine: '' })"
                >
                  Remove vehicle
                </Button>
              </div>
            </AlertDescription>
          </Alert>

          <ul v-else class="space-y-4" :class="{ 'opacity-60': loading }">
            <li v-for="item in data.items" :key="item.skuCode">
              <PartCard :item="item" :vehicle="vehicle" @check-warehouse="warehousePart = $event" />
            </li>
          </ul>
        </div>

        <nav v-if="data && totalPages > 1" aria-label="Pages" class="flex items-center justify-between">
          <Button
            type="button"
            variant="outline"
            :disabled="params.page <= 1"
            @click="update({ page: params.page - 1 })"
          >
            Previous
          </Button>
          <p class="text-sm text-muted-foreground">
            Page {{ params.page }} of {{ totalPages }}
          </p>
          <Button
            type="button"
            variant="outline"
            :disabled="params.page >= totalPages"
            @click="update({ page: params.page + 1 })"
          >
            Next
          </Button>
        </nav>
      </section>
    </div>

    <WarehouseDialog :part="warehousePart" @close="warehousePart = null" />
  </div>
</template>
