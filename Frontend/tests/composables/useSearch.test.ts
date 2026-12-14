import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { computed, ref } from 'vue'
import { ApiError, api } from '~/api/client'
import { useSearch } from '~/composables/useSearch'
import { apiQueryFromParams, paramsFromRoute } from '~/utils/search-params'
import { failure, ok, searchResponse } from '../helpers/api'

vi.mock('~/api/client', async (importOriginal) => {
  const actual = await importOriginal<typeof import('~/api/client')>()
  return { ...actual, api: { GET: vi.fn() } }
})
const get = vi.mocked(api.GET) as unknown as ReturnType<typeof vi.fn>

// useAsyncData is a Nuxt function, so the test supplies it. It records how it was called and gives
// back refs the test can fill, so the composable can be checked without a page.
const error = ref<unknown>(undefined)
const useAsyncData = vi.fn()

const params = computed(() => paramsFromRoute({ q: 'brake pads', brand: ['Bosch'] }))

beforeEach(() => {
  get.mockReset()
  useAsyncData.mockReset()
  error.value = undefined
  useAsyncData.mockResolvedValue({ data: ref(undefined), error, status: ref('idle'), refresh: vi.fn() })
  vi.stubGlobal('useAsyncData', useAsyncData)
})
afterEach(() => vi.unstubAllGlobals())

/** The function the composable gives to useAsyncData, to run it as Nuxt would. */
const fetcher = () => useAsyncData.mock.calls[0]?.[1] as (nuxt: unknown, ctx: { signal: AbortSignal }) => Promise<unknown>

describe('useSearch', () => {
  it('searches again when the parameters change', async () => {
    await useSearch(params)
    expect(useAsyncData.mock.calls[0]?.[2]).toEqual({ watch: [params] })
  })

  it('asks the API for the parameters of the URL, and can be cancelled', async () => {
    const response = searchResponse({ total: 5 })
    get.mockResolvedValue(ok(response))
    await useSearch(params)
    const signal = new AbortController().signal

    expect(await fetcher()(undefined, { signal })).toEqual(response)
    expect(get).toHaveBeenCalledWith('/search', { params: { query: apiQueryFromParams(params.value) }, signal })
    expect(get.mock.calls[0]?.[1].params.query).toMatchObject({ q: 'brake pads', brand: ['Bosch'] })
  })

  it('throws an ApiError when the API answers with an error', async () => {
    get.mockResolvedValue(failure(503, { detail: 'Search is unavailable.', code: 'search-unavailable', retryable: true }))
    await useSearch(params)
    await expect(fetcher()(undefined, { signal: new AbortController().signal })).rejects.toBeInstanceOf(ApiError)
  })

  it('has no failure until the search fails, and then says what the API answered', async () => {
    const { failure: reason } = await useSearch(params)
    expect(reason.value).toBeUndefined()

    error.value = new ApiError(503, { detail: 'Search is unavailable.', retryable: true })
    expect(reason.value).toEqual({ status: 503, problem: { detail: 'Search is unavailable.', retryable: true } })

    error.value = new TypeError('Failed to fetch')
    expect(reason.value).toEqual({})
  })
})
