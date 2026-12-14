<script setup lang="ts">
// The search form: the search text and the vehicle, held together. Each part is its own
// component and makes its own requests (suggestions, vehicle lists). This form only collects
// the values and emits them; the page decides what to do with them.
import type { Vehicle } from '~/utils/vehicle'

type Values = { q: string } & Vehicle

const props = defineProps<{ initial?: Values }>()
const emit = defineEmits<{ search: [values: Values] }>()

const vehicleOf = (v?: Partial<Vehicle>): Vehicle => ({
  make: v?.make ?? '',
  model: v?.model ?? '',
  year: v?.year ?? '',
  engine: v?.engine ?? '',
})

const q = ref(props.initial?.q ?? '')
const vehicle = ref<Vehicle>(vehicleOf(props.initial))

// The URL can change (back button, a filter chip): show what it holds.
watch(() => props.initial, (value) => {
  q.value = value?.q ?? ''
  vehicle.value = vehicleOf(value)
})

function submit() {
  emit('search', { q: q.value.trim(), ...vehicle.value })
}
</script>

<template>
  <form role="search" class="grid gap-5" @submit.prevent="submit">
    <SearchTextField v-model="q" @pick="submit" />
    <VehicleFields v-model="vehicle" />
    <div>
      <Button type="submit">
        Search
      </Button>
    </div>
  </form>
</template>
