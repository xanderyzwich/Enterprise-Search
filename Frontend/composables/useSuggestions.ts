// Type-ahead suggestions for the search text. It asks the API after a short pause in typing, so
// a fast typist sends one request and not one for each key. An answer for text that is no longer
// in the box is ignored. If the request fails, there are simply no suggestions: searching
// still works.
//
// Only Vue, VueUse and our own modules are used, so it runs in a plain unit test.
import { watchDebounced } from '@vueuse/core'
import { ref } from 'vue'
import type { Ref } from 'vue'
import { api, unwrap } from '~/api/client'
import type { SuggestionsResponse } from '~/types/api'

export type Suggestion = SuggestionsResponse['suggestions'][number]

const MIN_LENGTH = 2
const PAUSE_MS = 100

export function useSuggestions(text: Ref<string>) {
  const suggestions = ref<Suggestion[]>([])
  let latest = 0
  let pending: AbortController | undefined

  async function load(typed: string) {
    pending?.abort()
    const q = typed.trim()
    if (q.length < MIN_LENGTH) {
      suggestions.value = []
      return
    }
    const mine = ++latest
    pending = new AbortController()
    try {
      const response = await unwrap(api.GET('/search/suggestions', {
        params: { query: { q } },
        signal: pending.signal,
      }))
      if (mine === latest) suggestions.value = response.suggestions
    }
    catch {
      // A failed or cancelled request is not worth a message.
      if (mine === latest) suggestions.value = []
    }
  }

  watchDebounced(text, load, { debounce: PAUSE_MS })

  return { suggestions }
}
