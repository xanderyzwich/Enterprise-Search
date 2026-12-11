<script setup lang="ts">
// The search form: free text plus an optional vehicle. It only collects the values; the page
// decides what to do with them. Make, model and engine are text boxes until the API can list them.
const props = defineProps<{
  initial?: { q: string, make: string, model: string, year: string, engine: string }
}>()

const emit = defineEmits<{
  search: [values: { q: string, make: string, model: string, year: string, engine: string }]
}>()

const blank = { q: '', make: '', model: '', year: '', engine: '' }
const form = reactive({ ...blank, ...props.initial })

// The URL can change (back button, a filter chip): show what it holds.
watch(() => props.initial, value => Object.assign(form, blank, value))

function onYearInput(event: Event) {
  const input = event.target as HTMLInputElement
  input.value = sanitizeYear(input.value)
  form.year = input.value
}

function submit() {
  emit('search', {
    q: form.q.trim(),
    make: form.make.trim(),
    model: form.model.trim(),
    year: form.year,
    engine: form.engine.trim(),
  })
}
</script>

<template>
  <form role="search" class="grid gap-5" @submit.prevent="submit">
    <div class="grid gap-2">
      <Label for="q">What are you looking for?</Label>
      <Input
        id="q"
        v-model="form.q"
        type="search"
        placeholder="Part name, part number or brand"
        autocomplete="off"
      />
    </div>

    <fieldset class="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
      <legend class="mb-3 text-sm font-medium">
        Vehicle <span class="font-normal text-muted-foreground">(optional)</span>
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
        <Input id="make" v-model="form.make" placeholder="Honda" autocomplete="off" />
      </div>
      <div class="grid gap-2">
        <Label for="model">Model</Label>
        <Input id="model" v-model="form.model" placeholder="Civic" autocomplete="off" />
      </div>
      <div class="grid gap-2">
        <Label for="engine">Engine</Label>
        <Input id="engine" v-model="form.engine" placeholder="1.8L I4" autocomplete="off" />
      </div>
    </fieldset>

    <div>
      <Button type="submit">
        Search
      </Button>
    </div>
  </form>
</template>
