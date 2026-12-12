<script setup lang="ts">
// The search box with type-ahead. The shopper can always type freely and press Enter; the list
// only offers shortcuts. If the suggestion request fails, the box works as a plain text box.
import { watchDebounced } from '@vueuse/core'
import type { SuggestionsResponse } from '~/types/api'

type Suggestion = SuggestionsResponse['suggestions'][number]

defineProps<{ id: string }>()
const text = defineModel<string>({ required: true })
const emit = defineEmits<{ pick: [text: string] }>()

const MIN_LENGTH = 2

const suggestions = ref<Suggestion[]>([])
const open = ref(false)
let latest = 0
let pending: AbortController | undefined

// Items are chosen by a key, so a part and a category with the same text stay different.
const key = (s: Suggestion) => `${s.type}:${s.skuCode ?? s.text}`

const groups = computed(() => [
  { title: 'Categories', items: suggestions.value.filter(s => s.type === 'CATEGORY') },
  { title: 'Brands', items: suggestions.value.filter(s => s.type === 'BRAND') },
  { title: 'Parts', items: suggestions.value.filter(s => s.type === 'PART') },
].filter(g => g.items.length > 0))

async function load(typed: string) {
  pending?.abort()
  const typedText = typed.trim()
  if (typedText.length < MIN_LENGTH) {
    suggestions.value = []
    open.value = false
    return
  }
  const mine = ++latest
  pending = new AbortController()
  try {
    const response = await $fetch<SuggestionsResponse>('/api/search/suggestions', {
      query: { q: typedText },
      signal: pending.signal,
    })
    // Ignore an answer for text that is no longer in the box.
    if (mine !== latest) return
    suggestions.value = response.suggestions
    open.value = response.suggestions.length > 0
  }
  catch {
    // A failed or cancelled request is not worth a message: searching still works.
    if (mine === latest) {
      suggestions.value = []
      open.value = false
    }
  }
}

// Wait for a short pause in typing, so a fast typist sends one request, not one for each key.
watchDebounced(text, load, { debounce: 200 })

// The list highlights its first line when it opens. Enter should still search what the
// shopper typed, unless they moved to a suggestion with the arrow keys. The first ArrowDown
// only confirms the highlighted first line, so it does not skip it.
let moved = false
watch(suggestions, () => { moved = false })

function onKeydown(event: KeyboardEvent) {
  if (!open.value) return
  if (event.key === 'ArrowDown' && !moved) {
    moved = true
    event.stopImmediatePropagation()
    event.preventDefault()
  }
  else if (event.key === 'ArrowUp') {
    moved = true
  }
  else if (event.key === 'Enter' && !moved) {
    // Close the list and keep the event from the list; the form submits the typed text.
    open.value = false
    event.stopImmediatePropagation()
  }
}

function pick(value: unknown) {
  const chosen = suggestions.value.find(s => key(s) === value)
  if (!chosen) return
  open.value = false
  text.value = chosen.text
  emit('pick', chosen.text)
}
</script>

<template>
  <!-- model-value stays empty: the box shows what the shopper typed, and a pick is an event.
       The input is type=text, not search: Chrome clears a search input when Escape is pressed,
       and Escape here must only close the list. -->
  <Combobox
    v-model:open="open"
    model-value=""
    ignore-filter
    :reset-search-term-on-blur="false"
    :reset-search-term-on-select="false"
    @update:model-value="pick"
  >
    <ComboboxAnchor>
      <ComboboxInput
        :id="id"
        v-model="text"
        type="text"
        enterkeyhint="search"
        placeholder="Part name, part number or brand"
        autocomplete="off"
        class="h-8"
        @keydown.capture="onKeydown"
      />
    </ComboboxAnchor>
    <ComboboxList class="w-(--reka-combobox-anchor-width)">
      <ComboboxViewport>
        <ComboboxGroup v-for="group in groups" :key="group.title" :heading="group.title">
          <ComboboxItem v-for="item in group.items" :key="key(item)" :value="key(item)">
            <span class="flex-1 truncate">{{ item.text }}</span>
            <span v-if="item.skuCode" class="font-mono text-xs text-muted-foreground">{{ item.skuCode }}</span>
          </ComboboxItem>
        </ComboboxGroup>
      </ComboboxViewport>
    </ComboboxList>
  </Combobox>
</template>
