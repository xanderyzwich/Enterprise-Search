// The choices for the vehicle lists, loaded from the API. The lists are filled from the top
// down: every make, the models of the make, the engines of the make and model, and a complete
// year narrows all three. The composable loads again when the make, the model or the year
// changes, and it keeps the vehicle consistent with the lists it gets.
//
// Only Vue and our own modules are used, so it runs in a plain unit test.
import { computed, ref, watch } from 'vue'
import type { Ref } from 'vue'
import { api, unwrap } from '~/api/client'
import type { VehicleOptionsResponse } from '~/types/api'
import { fitVehicleToOptions } from '~/utils/vehicle'
import type { Vehicle } from '~/utils/vehicle'

export function useVehicleOptions(vehicle: Ref<Vehicle>) {
  const options = ref<VehicleOptionsResponse>({ makes: [], models: [], engines: [] })
  const loaded = ref(false)
  const failed = ref(false)
  let latest = 0

  // Only a complete year narrows the lists.
  const year = computed(() => (/^\d{4}$/.test(vehicle.value.year) ? Number(vehicle.value.year) : undefined))

  async function load() {
    const mine = ++latest
    const { make, model } = vehicle.value
    try {
      const response = await unwrap(api.GET('/vehicle/options', {
        params: { query: { make: make || undefined, model: model || undefined, year: year.value } },
      }))
      // The choices changed while waiting: a newer request is on its way.
      if (mine !== latest) return
      options.value = response
      failed.value = false
      loaded.value = true
      const fitted = fitVehicleToOptions(vehicle.value, response)
      if (fitted.make !== vehicle.value.make || fitted.model !== vehicle.value.model || fitted.engine !== vehicle.value.engine) {
        vehicle.value = fitted
      }
    }
    catch {
      if (mine === latest) failed.value = true
    }
  }

  watch(
    () => [vehicle.value.make, vehicle.value.model, year.value] as const,
    ([make, model], before) => {
      // The lists below a changed choice are emptied at once, so the old ones cannot be picked
      // while the new ones load.
      if (before && make !== before[0]) options.value = { ...options.value, models: [], engines: [] }
      else if (before && model !== before[1]) options.value = { ...options.value, engines: [] }
      load()
    },
    { immediate: true },
  )

  return { options, loaded, failed }
}
