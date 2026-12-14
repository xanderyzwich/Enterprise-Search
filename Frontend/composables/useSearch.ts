// The search results for the parameters in the page URL. The request runs again when the
// parameters change. This composable uses Nuxt's data fetching, so it is part of the page's
// lifecycle: use it in a page and wait for it.
//
// `failure` is set when the search failed. It says what the API answered (`status`, `problem`);
// a failed connection has neither.
import { computed } from 'vue'
import type { ComputedRef } from 'vue'
import { api, describeFailure, unwrap } from '~/api/client'
import type { SearchResponse } from '~/types/api'
import { apiQueryFromParams } from '~/utils/search-params'
import type { SearchParams } from '~/utils/search-params'

export async function useSearch(params: ComputedRef<SearchParams>) {
  const { data, error, status, refresh } = await useAsyncData<SearchResponse>(
    'search',
    (_nuxt, { signal }) => unwrap(api.GET('/search', { params: { query: apiQueryFromParams(params.value) }, signal })),
    { watch: [params] },
  )
  const failure = computed(() => (error.value ? describeFailure(error.value) : undefined))
  return { data, failure, status, refresh }
}
