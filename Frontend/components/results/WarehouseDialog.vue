<script setup lang="ts">
// The warehouse count, loaded when the shopper asks. It uses the browser's own <dialog>:
// focus, the Escape key and the backdrop come with it.
import { useWarehouseCheck } from '~/composables/useWarehouseCheck'
import type { SearchItem } from '~/types/api'

const props = defineProps<{ part: SearchItem | null }>()
const emit = defineEmits<{ close: [] }>()

const dialog = ref<HTMLDialogElement>()
const { state, stock, message, load } = useWarehouseCheck()

watch(() => props.part, (part) => {
  if (!part) {
    dialog.value?.close()
    return
  }
  dialog.value?.showModal()
  load(part.skuCode)
})
</script>

<template>
  <dialog
    ref="dialog"
    aria-labelledby="warehouse-title"
    class="m-auto w-full max-w-md rounded-xl border bg-card p-6 text-card-foreground shadow-lg backdrop:bg-black/50"
    @close="emit('close')"
  >
    <div v-if="part" class="space-y-4">
      <div>
        <h2 id="warehouse-title" class="text-lg font-semibold">
          Warehouse inventory
        </h2>
        <p class="text-sm text-muted-foreground">
          {{ part.name }} <span class="font-mono">({{ part.skuCode }})</span>
        </p>
      </div>

      <div aria-live="polite">
        <Skeleton v-if="state === 'loading'" class="h-10 w-40" />
        <p v-else-if="state === 'ready' && stock" class="text-3xl font-semibold">
          {{ stock.warehouse }}
          <span class="text-base font-normal text-muted-foreground">
            {{ stock.warehouse === 1 ? 'unit' : 'units' }} in the warehouse
          </span>
        </p>
        <Alert v-else-if="state === 'error'" variant="destructive">
          <AlertDescription>{{ message }}</AlertDescription>
        </Alert>
      </div>

      <form method="dialog" class="flex justify-end gap-2">
        <Button v-if="state === 'error'" type="button" variant="outline" @click="part && load(part.skuCode)">
          Try again
        </Button>
        <Button type="submit">
          Close
        </Button>
      </form>
    </div>
  </dialog>
</template>
