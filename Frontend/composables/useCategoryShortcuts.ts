// The category shortcuts of the home page. They come from the facets of an empty search. If the
// API is down there are no shortcuts, and the page works without them.
import { computed } from 'vue'
import { api, unwrap } from '~/api/client'

const SHORTCUTS = 12

export async function useCategoryShortcuts() {
  const { data } = await useAsyncData('home-categories', () => unwrap(api.GET('/search', { params: { query: { pageSize: 1 } } })))
  return computed(() => data.value?.facets.find(f => f.name === 'category')?.values.slice(0, SHORTCUTS) ?? [])
}
