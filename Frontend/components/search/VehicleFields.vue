<script setup lang="ts">
// The vehicle: model year, make, model and engine. It gets its choices from useVehicleOptions, so
// a page can use it alone or inside a form. Its value is a Vehicle.
//
// The form is filled from the top down. Every make is listed; the models are those of the
// make, and the engines those of the make and model. A year narrows all three lists. A list
// stays disabled until the one above it has a choice, and changing a choice clears the ones
// below it.
import { useVehicleOptions } from '~/composables/useVehicleOptions'
import { emptyVehicle, hasVehicle, sanitizeYear } from '~/utils/vehicle'
import type { Vehicle } from '~/utils/vehicle'

const vehicle = defineModel<Vehicle>({ required: true })

const { options, loaded, failed } = useVehicleOptions(vehicle)

const noVehicles = computed(() => loaded.value && !options.value.makes.length)
const chosen = computed(() => hasVehicle(vehicle.value))

// A higher choice clears the ones below it.
const setMake = (make: string) => { vehicle.value = { ...vehicle.value, make, model: '', engine: '' } }
const setModel = (model: string) => { vehicle.value = { ...vehicle.value, model, engine: '' } }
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
