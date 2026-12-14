<script setup lang="ts">
import type { SearchItem } from '~/types/api'
import { brandTypeLabel, formatPrice } from '~/utils/format'

defineProps<{
  item: SearchItem
  /** The vehicle the shopper chose, for example "2015 Honda Civic". Empty when none. */
  vehicle: string
}>()

defineEmits<{ checkWarehouse: [item: SearchItem] }>()
</script>

<template>
  <Card data-testid="part-card" :data-sku-code="item.skuCode">
    <CardContent class="flex flex-col gap-4 sm:flex-row sm:items-center">
      <div class="min-w-0 flex-1 space-y-2">
        <h2 class="text-lg leading-snug font-semibold [&_mark]:rounded-sm [&_mark]:bg-amber-200/70 [&_mark]:px-0.5 [&_mark]:text-inherit dark:[&_mark]:bg-amber-400/30">
          <!-- The API escapes the part text; the only tags in a highlight are <mark>. -->
          <!-- eslint-disable-next-line vue/no-v-html -->
          <span v-html="item.highlightedName" />
        </h2>
        <p class="flex flex-wrap items-center gap-x-2 gap-y-1 text-sm text-muted-foreground">
          <span>Part number <span class="font-mono text-foreground">{{ item.skuCode }}</span></span>
          <span aria-hidden="true">·</span>
          <span>{{ item.brand }}</span>
          <Badge variant="secondary">
            {{ brandTypeLabel(item.brandType) }}
          </Badge>
          <span aria-hidden="true">·</span>
          <span>{{ item.category }}</span>
        </p>
        <!-- eslint-disable-next-line vue/no-v-html -->
        <p v-if="item.snippet" class="text-sm text-muted-foreground [&_mark]:rounded-sm [&_mark]:bg-amber-200/70 [&_mark]:px-0.5 [&_mark]:text-inherit dark:[&_mark]:bg-amber-400/30" v-html="item.snippet" />
        <p v-if="item.universal">
          <Badge variant="outline">
            Universal fit
          </Badge>
        </p>
        <p v-else-if="vehicle">
          <Badge variant="outline">
            Fits your {{ vehicle }}
          </Badge>
        </p>
      </div>

      <div class="flex shrink-0 flex-col gap-2 sm:w-56 sm:items-end sm:text-right">
        <p class="text-2xl font-semibold">
          {{ formatPrice(item.price) }}
        </p>
        <p v-if="item.inStock" class="text-sm font-medium text-green-700 dark:text-green-400">
          In stock here: {{ item.onHand }}
        </p>
        <p v-else class="text-sm font-medium text-destructive">
          Out of stock here
        </p>
        <Button
          type="button"
          :variant="item.inStock ? 'outline' : 'default'"
          @click="$emit('checkWarehouse', item)"
        >
          Check warehouse inventory
        </Button>
      </div>
    </CardContent>
  </Card>
</template>
