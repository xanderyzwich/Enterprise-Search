// Small rules for the filter lists. Plain TypeScript, no Vue.
import { brandTypeLabel } from '~/utils/format'
import { PRICE_BUCKETS } from '~/utils/search-params'
import type { SearchParams } from '~/utils/search-params'

/** The list with the value added, or removed when it is already there. The list is not changed. */
export const toggled = (list: string[], value: string): string[] =>
  list.includes(value) ? list.filter(v => v !== value) : [...list, value]

/** A chosen filter, as the chip the shopper sees. `patch` is the change that removes it. */
export interface FilterChip {
  label: string
  patch: Partial<SearchParams>
}

/** One chip for each chosen category, brand, brand type and price range. */
export function chipsFor(params: SearchParams): FilterChip[] {
  const price = PRICE_BUCKETS.find(bucket => bucket.key === params.price)
  return [
    ...params.category.map(value => ({ label: value, patch: { category: toggled(params.category, value) } })),
    ...params.brand.map(value => ({ label: value, patch: { brand: toggled(params.brand, value) } })),
    ...params.brandType.map(value => ({ label: brandTypeLabel(value), patch: { brandType: toggled(params.brandType, value) } })),
    ...(price ? [{ label: price.label, patch: { price: '' } }] : []),
  ]
}
