import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { reactive } from 'vue'
import { useSearchUrl } from '~/composables/useSearchUrl'

// useRoute and useRouter are Nuxt functions, so the test supplies them. The route is reactive, as
// the real one is, and the router only records where it was told to go.
const route = reactive<{ query: Record<string, string | string[]> }>({ query: {} })
const push = vi.fn()

beforeEach(() => {
  route.query = {}
  push.mockReset()
  vi.stubGlobal('useRoute', () => route)
  vi.stubGlobal('useRouter', () => ({ push }))
})
afterEach(() => vi.unstubAllGlobals())

const lastQuery = () => push.mock.calls.at(-1)?.[0].query

describe('useSearchUrl', () => {
  it('reads the parameters from the URL, and follows it when it changes', () => {
    route.query = { q: 'brake pads', brand: ['Bosch', 'Raybestos'], page: '3' }
    const { params } = useSearchUrl()
    expect(params.value).toMatchObject({ q: 'brake pads', brand: ['Bosch', 'Raybestos'], page: 3 })

    route.query = { q: 'oil filter' }
    expect(params.value).toMatchObject({ q: 'oil filter', brand: [], page: 1 })
  })

  it('goes to the search page with the changed parameter and keeps the others', async () => {
    route.query = { q: 'brake pads', make: 'Honda' }
    const { update } = useSearchUrl()
    await update({ brand: ['Bosch'] })
    expect(push.mock.calls[0]?.[0].path).toBe('/search')
    expect(lastQuery()).toEqual({ q: 'brake pads', make: 'Honda', brand: ['Bosch'] })
  })

  it('goes back to page 1 when a filter changes, and keeps the page when only the page changes', async () => {
    route.query = { q: 'brake pads', page: '3' }
    const { update } = useSearchUrl()
    await update({ sort: 'price-asc' })
    expect(lastQuery()).toEqual({ q: 'brake pads', sort: 'price-asc' })

    await update({ page: 4 })
    expect(lastQuery()).toEqual({ q: 'brake pads', page: '4' })
  })

  it('starts a new search with nothing but the values it is given', async () => {
    route.query = { q: 'brake pads', brand: ['Bosch'], sort: 'price-asc', page: '2' }
    const { newSearch } = useSearchUrl()
    await newSearch({ q: 'oil filter' })
    expect(lastQuery()).toEqual({ q: 'oil filter' })
  })
})
