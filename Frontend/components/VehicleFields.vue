<script setup lang="ts">
// The vehicle: model year, make, model and engine. It makes its own requests for the choices, so
// a page can use it alone or inside a form. Its value is a Vehicle.
//
// The form is filled from the top down. Every make is listed; the models are those of the
// make, and the engines those of the make and model. A year narrows all three lists. A list
// stays disabled until the one above it has a choice, and changing a choice clears the ones
// below it.
import type { VehicleOptionsResponse } from '~/types/api'
import { emptyVehicle, hasVehicle, sanitizeYear } from '~/utils/vehicle'
import type { Vehicle } from '~/utils/vehicle'

const vehicle = defineModel<Vehicle>({ required: true })

const options = ref<VehicleOptionsResponse>({ makes: [], models: [], engines: [] })
const loaded = ref(false)
const failed = ref(false)
let latest = 0

// Only a complete year narrows the lists.
const yearForOptions = computed(() => (/^\d{4}$/.test(vehicle.value.year) ? vehicle.value.year : undefined))

const noVehicles = computed(() => loaded.value && !options.value.makes.length)
const chosen = computed(() => hasVehicle(vehicle.value))

async function load() {
  const mine = ++latest
  const { make, model } = vehicle.value
  try {
    const response = await $fetch<VehicleOptionsResponse>('/api/vehicle/options', {
      query: { make: make || undefined, model: model || undefined, year: yearForOptions.value },
    })
    // The choices changed while waiting: a newer request is on its way.
    if (mine !== latest) return
    options.value = response
    failed.value = false
    loaded.value = true
    dropChoicesThatDoNotFit()
  }
  catch {
    if (mine === latest) failed.value = true
  }
}

/** A value that is not in its list (a typed URL, or a year that has no such car) is cleared, with all below it. */
function dropChoicesThatDoNotFit() {
  const v = { ...vehicle.value }
  if (v.make && !options.value.makes.includes(v.make)) v.make = ''
  if (!v.make) v.model = ''
  if (v.model && !options.value.models.includes(v.model)) v.model = ''
  if (!v.model) v.engine = ''
  if (v.engine && !options.value.engines.includes(v.engine)) v.engine = ''
  if (v.make !== vehicle.value.make || v.model !== vehicle.value.model || v.engine !== vehicle.value.engine) {
    vehicle.value = v
  }
}

onMounted(load)
watch(() => [vehicle.value.make, vehicle.value.model, yearForOptions.value], load)

// The lists below a changed choice are emptied at once, so the old ones cannot be picked while
// the new ones load.
function setMake(make: string) {
  options.value = { ...options.value, models: [], engines: [] }
  vehicle.value = { ...vehicle.value, make, model: '', engine: '' }
}

function setModel(model: string) {
  options.value = { ...options.value, engines: [] }
  vehicle.value = { ...vehicle.value, model, engine: '' }
}


const setEngine = (engine: string) => { vehicle.value = { ...vehicle.value, engine } }

function onYearInput(event: Event) {
  const input = event.target as HTMLInputElement
  input.value = sanitizeYear(input.value)
  vehicle.value = { ...vehicle.value, year: input.value }
}
</script>

<template>
  <fieldset class="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
    <legend class="mb-3 flex items-baseline gap-3 text-sm font-medium">
      <span>Vehicle <span class="font-normal text-muted-foreground">(optional)</span></span>
      <Button
        v-if="chosen"
        type="button"
        variant="link"
        size="sm"
        class="h-auto p-0"
        @click="vehicle = emptyVehicle()"
      >
        Clear vehicle
      </Button>
    </legend>
    <div class="grid gap-2">
      <Label for="year">Model year</Label>
      <Input
        id="year"
        :model-value="vehicle.year"
        inputmode="numeric"
        maxlength="4"
        pattern="\d{4}"
        title="Four digits, for example 2015"
        placeholder="2015"
        autocomplete="off"
        @input="onYearInput"
      />
    </div>
    <div class="grid gap-2">
      <Label for="make">Make</Label>
      <NativeSelect id="make" class="w-full" :model-value="vehicle.make" @update:model-value="setMake(String($event))">
        <NativeSelectOption value="">
          Any make
        </NativeSelectOption>
        <NativeSelectOption v-for="make in options.makes" :key="make" :value="make">
          {{ make }}
        </NativeSelectOption>
      </NativeSelect>
    </div>
    <div class="grid gap-2">
      <Label for="model">Model</Label>
      <NativeSelect
        id="model"
        class="w-full"
        :disabled="!vehicle.make"
        :model-value="vehicle.model"
        @update:model-value="setModel(String($event))"
      >
        <NativeSelectOption value="">
          Any model
        </NativeSelectOption>
        <NativeSelectOption v-for="model in options.models" :key="model" :value="model">
          {{ model }}
        </NativeSelectOption>
      </NativeSelect>
    </div>
    <div class="grid gap-2">
      <Label for="engine">Engine</Label>
      <NativeSelect
        id="engine"
        class="w-full"
        :disabled="!vehicle.model"
        :model-value="vehicle.engine"
        @update:model-value="setEngine(String($event))"
      >
        <NativeSelectOption value="">
          Any engine
        </NativeSelectOption>
        <NativeSelectOption v-for="engine in options.engines" :key="engine" :value="engine">
          {{ engine }}
        </NativeSelectOption>
      </NativeSelect>
    </div>
    <p v-if="noVehicles" class="text-sm text-muted-foreground sm:col-span-2 lg:col-span-4">
      No vehicle matches this year. Change the year or clear the vehicle.
    </p>
    <p v-if="failed" class="text-sm text-destructive sm:col-span-2 lg:col-span-4">
      The vehicle lists could not be loaded. You can still search without a vehicle.
    </p>
  </fieldset>
</template>
