<script setup lang="ts">
// The search form: free text with type-ahead, and an optional vehicle. It only collects the
// values; the page decides what to do with them.
//
// Make, model and engine are lists from the API. Each list shows only what fits the other
// choices, and a choice that no longer fits is cleared. The model year is typed (four digits)
// and narrows the lists too.
import type { VehicleOptionsResponse } from '~/types/api'

type Values = { q: string, make: string, model: string, year: string, engine: string }

const props = defineProps<{ initial?: Values }>()
const emit = defineEmits<{ search: [values: Values] }>()

const blank: Values = { q: '', make: '', model: '', year: '', engine: '' }
const form = reactive<Values>({ ...blank, ...props.initial })

// The URL can change (back button, a filter chip): show what it holds.
watch(() => props.initial, value => Object.assign(form, blank, value))

const options = ref<VehicleOptionsResponse>({ makes: [], models: [], engines: [] })
const optionsFailed = ref(false)
const optionsLoaded = ref(false)

// Only a complete year narrows the lists.
const yearForOptions = computed(() => (/^\d{4}$/.test(form.year) ? form.year : undefined))

async function loadOptions() {
  try {
    options.value = await $fetch<VehicleOptionsResponse>('/api/vehicle/options', {
      query: {
        make: form.make || undefined,
        model: form.model || undefined,
        year: yearForOptions.value,
        engine: form.engine || undefined,
      },
    })
    optionsFailed.value = false
    optionsLoaded.value = true
    // A choice that is not in its list any more does not fit the others: clear it.
    if (form.make && !options.value.makes.includes(form.make)) form.make = ''
    if (form.model && !options.value.models.includes(form.model)) form.model = ''
    if (form.engine && !options.value.engines.includes(form.engine)) form.engine = ''
  }
  catch {
    optionsFailed.value = true
  }
}

onMounted(loadOptions)
watch(() => [form.make, form.model, form.engine, yearForOptions.value], loadOptions)

const noVehicles = computed(() => optionsLoaded.value && !options.value.makes.length
  && !options.value.models.length && !options.value.engines.length)

function onYearInput(event: Event) {
  const input = event.target as HTMLInputElement
  input.value = sanitizeYear(input.value)
  form.year = input.value
}

function submit() {
  emit('search', {
    q: form.q.trim(),
    make: form.make,
    model: form.model,
    year: form.year,
    engine: form.engine,
  })
}

function clearVehicle() {
  Object.assign(form, { make: '', model: '', year: '', engine: '' })
}
</script>

<template>
  <form role="search" class="grid gap-5" @submit.prevent="submit">
    <div class="grid gap-2">
      <Label for="q">What are you looking for?</Label>
      <SuggestInput id="q" v-model="form.q" @pick="submit" />
    </div>

    <fieldset class="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
      <legend class="mb-3 flex items-baseline gap-3 text-sm font-medium">
        <span>Vehicle <span class="font-normal text-muted-foreground">(optional)</span></span>
        <Button
          v-if="form.make || form.model || form.year || form.engine"
          type="button"
          variant="link"
          size="sm"
          class="h-auto p-0"
          @click="clearVehicle"
        >
          Clear vehicle
        </Button>
      </legend>
      <div class="grid gap-2">
        <Label for="year">Model year</Label>
        <Input
          id="year"
          :model-value="form.year"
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
        <NativeSelect id="make" v-model="form.make" class="w-full">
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
        <NativeSelect id="model" v-model="form.model" class="w-full">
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
        <NativeSelect id="engine" v-model="form.engine" class="w-full">
          <NativeSelectOption value="">
            Any engine
          </NativeSelectOption>
          <NativeSelectOption v-for="engine in options.engines" :key="engine" :value="engine">
            {{ engine }}
          </NativeSelectOption>
        </NativeSelect>
      </div>
      <p v-if="noVehicles" class="text-sm text-muted-foreground sm:col-span-2 lg:col-span-4">
        No vehicle matches these choices. Change the year or clear the vehicle.
      </p>
      <p v-if="optionsFailed" class="text-sm text-destructive sm:col-span-2 lg:col-span-4">
        The vehicle lists could not be loaded. You can still search without a vehicle.
      </p>
    </fieldset>

    <div>
      <Button type="submit">
        Search
      </Button>
    </div>
  </form>
</template>
