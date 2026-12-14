// The search parameters of the page, and the ways to change them. The URL is the state: back,
// refresh and a copied link all work, and nothing else keeps the filters. A change pushes a new
// URL, and the page reads its parameters from it again.
//
// This composable uses the router, so it belongs to a page.
import { computed } from 'vue'
import { paramsFromRoute, routeQueryFromParams } from '~/utils/search-params'
import type { SearchParams } from '~/utils/search-params'

export function useSearchUrl() {
  const route = useRoute()
  const router = useRouter()

  const params = computed(() => paramsFromRoute(route.query))

  /** Changes some parameters. A new filter or sort starts again on page 1. */
  function update(patch: Partial<SearchParams>) {
    const next = { ...params.value, ...patch }
    if (!('page' in patch)) next.page = 1
    return router.push({ path: '/search', query: routeQueryFromParams(next) })
  }

  /** A new search keeps nothing but what the form holds. */
  function newSearch(values: Partial<SearchParams>) {
    return router.push({ path: '/search', query: routeQueryFromParams({ ...paramsFromRoute({}), ...values }) })
  }

  return { params, update, newSearch }
}
