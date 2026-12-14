<script setup lang="ts">
// Filters built from the facets of the current results: only values that exist, with counts.
// A chosen value stays in the list even when other filters leave it with no hits, so it can be unchosen.
import type { Facet } from '~/types/api'
import { toggled } from '~/utils/filters'
import { brandTypeLabel } from '~/utils/format'
import { PRICE_BUCKETS } from '~/utils/search-params'
import type { SearchParams } from '~/utils/search-params'

const props = defineProps<{ facets: Facet[], params: SearchParams }>()
const emit = defineEmits<{ update: [patch: Partial<SearchParams>] }>()

interface Option { value: string, label: string, count: number }

function options(name: Facet['name'], selected: string[], label: (value: string) => string): Option[] {
  const found = props.facets.find(f => f.name === name)?.values.filter(v => v.count > 0) ?? []
  const missing = selected.filter(s => !found.some(f => f.value === s)).map(value => ({ value, count: 0 }))
  return [...found, ...missing].map(v => ({ value: v.value, label: label(v.value), count: v.count }))
}

const VISIBLE = 8
const expanded = reactive<Record<string, boolean>>({})

/** The first few options, plus any that are chosen. All of them after "Show all". */
function visible(key: string, all: Option[], selected: string[]): Option[] {
  if (expanded[key]) return all
  return all.filter((o, i) => i < VISIBLE || selected.includes(o.value))
}

const groups = computed(() => [
  { key: 'category', title: 'Category', selected: props.params.category, options: options('category', props.params.category, v => v) },
  { key: 'brand', title: 'Brand', selected: props.params.brand, options: options('brand', props.params.brand, v => v) },
  { key: 'brandType', title: 'Type', selected: props.params.brandType, options: options('brand_type', props.params.brandType, brandTypeLabel) },
].filter(g => g.options.length > 0))

const priceCounts = computed(() => new Map(
  (props.facets.find(f => f.name === 'price')?.values ?? []).map(v => [v.value, v.count]),
))

const priceOptions = computed(() => PRICE_BUCKETS
  .map(b => ({ key: b.key, label: b.label, count: priceCounts.value.get(b.key) ?? 0 }))
  .filter(b => b.count > 0 || b.key === props.params.price))

function toggle(key: 'category' | 'brand' | 'brandType', value: string) {
  emit('update', { [key]: toggled(props.params[key], value) })
}
</script>

<template>
  <div class="divide-y">
    <details v-for="group in groups" :key="group.key" open class="py-3 first:pt-0">
      <summary class="cursor-pointer text-sm font-semibold">
        {{ group.title }}
      </summary>
      <ul class="mt-2 space-y-1.5">
        <li v-for="option in visible(group.key, group.options, group.selected)" :key="option.value">
          <label class="flex cursor-pointer items-center gap-2 text-sm">
            <input
              type="checkbox"
              class="size-4 accent-primary"
              :checked="group.selected.includes(option.value)"
              @change="toggle(group.key as 'category' | 'brand' | 'brandType', option.value)"
            >
            <span class="flex-1">{{ option.label }}</span>
            <span class="text-muted-foreground">{{ option.count }}</span>
          </label>
        </li>
      </ul>
      <Button
        v-if="group.options.length > VISIBLE"
        type="button"
        variant="link"
        size="sm"
        class="mt-1 h-auto px-0"
        :aria-expanded="!!expanded[group.key]"
        @click="expanded[group.key] = !expanded[group.key]"
      >
        {{ expanded[group.key] ? 'Show fewer' : `Show all ${group.options.length}` }}
      </Button>
    </details>

    <details v-if="priceOptions.length" open class="py-3">
      <summary class="cursor-pointer text-sm font-semibold">
        Price
      </summary>
      <ul class="mt-2 space-y-1.5">
        <li>
          <label class="flex cursor-pointer items-center gap-2 text-sm">
            <input
              type="radio"
              name="price"
              class="size-4 accent-primary"
              :checked="params.price === ''"
              @change="emit('update', { price: '' })"
            >
            <span class="flex-1">Any price</span>
          </label>
        </li>
        <li v-for="option in priceOptions" :key="option.key">
          <label class="flex cursor-pointer items-center gap-2 text-sm">
            <input
              type="radio"
              name="price"
              class="size-4 accent-primary"
              :checked="params.price === option.key"
              @change="emit('update', { price: option.key })"
            >
            <span class="flex-1">{{ option.label }}</span>
            <span class="text-muted-foreground">{{ option.count }}</span>
          </label>
        </li>
      </ul>
    </details>
  </div>
</template>
