<script setup lang="ts">
// Says that the results come from a looser search than the one the shopper typed. It is a quiet
// line, not an alert: the results are usually good. It is announced like the result count.
import { relaxationNotice } from '~/utils/relaxation'
import type { SearchResponse } from '~/types/api'

const props = defineProps<{ relaxation: NonNullable<SearchResponse['relaxation']>, typed: string }>()
const text = computed(() => relaxationNotice(props.relaxation, props.typed))
</script>

<template>
  <p data-testid="relaxed-notice" role="status" class="text-sm text-muted-foreground">{{ text }}</p>
</template>
