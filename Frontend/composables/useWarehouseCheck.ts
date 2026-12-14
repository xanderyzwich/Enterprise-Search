// The warehouse count of one part, loaded when the shopper asks.
//
// Only Vue and our own modules are used, so it runs in a plain unit test.
import { ref } from 'vue'
import { api, unwrap, ApiError } from '~/api/client'
import type { WarehouseCheck } from '~/types/api'

export function useWarehouseCheck() {
  const state = ref<'loading' | 'ready' | 'error'>('loading')
  const stock = ref<WarehouseCheck | null>(null)
  const message = ref('')
  let latest = 0

  async function load(skuCode: string) {
    const mine = ++latest
    state.value = 'loading'
    stock.value = null
    try {
      const response = await unwrap(api.GET('/sku/warehouse-check/{code}', { params: { path: { code: skuCode } } }))
      if (mine !== latest) return
      stock.value = response
      state.value = 'ready'
    }
    catch (e) {
      if (mine !== latest) return
      message.value = (e instanceof ApiError && e.problem?.detail) || 'The warehouse count could not be loaded.'
      state.value = 'error'
    }
  }

  return { state, stock, message, load }
}
