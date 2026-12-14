<script setup lang="ts">
// The search text with its label and type-ahead. It gets its suggestions from useSuggestions, so a
// page can use it alone or inside a form. The shopper can always type freely; the list only offers
// shortcuts. If the suggestions cannot be loaded, the box works as a plain text box.
//
// With the list open, the first line is highlighted: Enter picks it, and the arrow keys move.
// Escape closes the list and keeps the text, and Enter then submits the form as usual.
import { useSuggestions } from '~/composables/useSuggestions'
import { MAX_TEXT_LENGTH } from '~/utils/search-params'
import type { Suggestion } from '~/composables/useSuggestions'

withDefaults(defineProps<{ id?: string, label?: string }>(), {
  id: 'q',
  label: 'What are you looking for?',
})
const text = defineModel<string>({ required: true })
const emit = defineEmits<{ pick: [text: string] }>()

const { suggestions } = useSuggestions(text)

// The list opens when there is something to show. The shopper closes it with Escape or a pick.
const open = ref(false)
watch(suggestions, (list) => { open.value = list.length > 0 })

// Items are chosen by a key, so a part and a category with the same text stay different.
const key = (s: Suggestion) => `${s.type}:${s.skuCode ?? s.text}`

const groups = computed(() => [
  { title: 'Categories', items: suggestions.value.filter(s => s.type === 'CATEGORY') },
  { title: 'Brands', items: suggestions.value.filter(s => s.type === 'BRAND') },
  { title: 'Parts', items: suggestions.value.filter(s => s.type === 'PART') },
].filter(g => g.items.length > 0))

function pick(value: unknown) {
  const chosen = suggestions.value.find(s => key(s) === value)
  if (!chosen) return
  open.value = false
  text.value = chosen.text
  emit('pick', chosen.text)
}
</script>

<template>
  <div class="grid gap-2">
    <Label :for="id">{{ label }}</Label>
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
          :maxlength="MAX_TEXT_LENGTH"
          enterkeyhint="search"
          placeholder="Part name, part number or brand"
          autocomplete="off"
          class="h-8"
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
  </div>
</template>
