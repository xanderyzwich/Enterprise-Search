// The API types the pages use. They come from API/openapi.json through types/api.generated.ts,
// so they cannot drift from the API. To change one, change the Java record and run
// ./sync-api-types.sh (the pre-commit hook does this for you).
import type { components } from './api.generated'

type Schemas = components['schemas']

export type SearchItem = Schemas['Item']
export type Facet = Schemas['Facet']
export type FacetValue = Schemas['FacetValue']
export type SearchResponse = Schemas['SearchResponse']
export type WarehouseCheck = Schemas['WarehouseCheckResponse']
/** RFC 9457 problem details. A 503 also has `code` and `retryable`. */
export type Problem = Schemas['ProblemResponse']
