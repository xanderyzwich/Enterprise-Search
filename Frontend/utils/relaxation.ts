// The line above the results when the API ran a looser search because no part matched the text as
// typed. See the `relaxation` field of the search response.
import type { SearchResponse } from '~/types/api'

type Relaxation = NonNullable<SearchResponse['relaxation']>

/** Plain text: the component shows it as text, never as HTML. */
export function relaxationNotice(relaxation: Relaxation, typed: string): string {
  if (relaxation.kind === 'PRODUCT_WORD_ONLY') {
    return `No part matches "${typed}". Showing results for "${relaxation.searchedText}".`
  }
  return `No part has every word of "${typed}". Showing parts that match most of them.`
}
