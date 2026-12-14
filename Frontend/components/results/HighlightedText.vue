<script setup lang="ts">
// Text with the matched words marked. It builds text nodes and <mark> elements, never HTML, so
// text from the API cannot add any other element to the page. See utils/highlight.ts.
import { parseHighlight } from '~/utils/highlight'

const props = defineProps<{ text: string }>()
const parts = computed(() => parseHighlight(props.text))
</script>

<template>
  <template v-for="(part, i) in parts" :key="i"><mark v-if="part.marked">{{ part.text }}</mark><template v-else>{{ part.text }}</template></template>
</template>
