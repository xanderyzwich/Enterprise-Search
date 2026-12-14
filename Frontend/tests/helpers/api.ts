// Helpers for tests of code that calls the API client. The client itself is replaced in each test
// file with vi.mock('~/api/client'); these build the answers it gives.
//
// Build every body with the typed builders below, not with a bare object. They take the generated API
// types, so when the contract changes (a field is added, renamed or removed) the tests stop compiling
// until the fakes follow. The type check (npm run typecheck) covers the test files too.
import type { Problem, SearchResponse, SuggestionsResponse, VehicleOptionsResponse, WarehouseCheck } from '~/types/api'

/** A successful answer. */
export const ok = <T>(data: T) => ({ data, response: new Response(null, { status: 200 }) })

/** An error answer. `problem` is the body, for example a 503 problem with a detail. */
export const failure = (status: number, problem?: Problem) => ({
  error: problem,
  response: new Response(null, { status }),
})

/** A promise that the test finishes by hand, to control the order of the answers. */
export function deferred<T>() {
  let resolve!: (value: T) => void
  const promise = new Promise<T>((r) => { resolve = r })
  return { promise, resolve }
}

// Typed bodies. Required fields have a plain default, so a test names only what it looks at.

export const searchResponse = (overrides: Partial<SearchResponse> = {}): SearchResponse =>
  ({ total: 0, page: 1, pageSize: 24, items: [], facets: [], ...overrides })

export const vehicleLists = (makes: string[] = [], models: string[] = [], engines: string[] = []): VehicleOptionsResponse =>
  ({ makes, models, engines })

export const suggestionList = (...texts: string[]): SuggestionsResponse =>
  ({ suggestions: texts.map(text => ({ type: 'CATEGORY', text })) })

export const stockOf = (skuCode: string, warehouse: number): WarehouseCheck => ({ skuCode, name: 'Part', warehouse })
