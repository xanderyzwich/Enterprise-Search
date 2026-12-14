// The API types the pages use. They come from API/openapi.json through types/api.generated.ts,
// so they cannot drift from the API. To change one, change the Java record and run
// ./sync-api-types.sh (the pre-commit hook does this for you).
import type { components, paths } from './api.generated'

type Schemas = components['schemas']

export type SearchItem = Schemas['Item']
export type Facet = Schemas['Facet']
export type FacetValue = Schemas['FacetValue']
export type SearchResponse = Schemas['SearchResponse']
/** The query parameters of GET /search, as the API describes them. */
export type SearchQuery = NonNullable<paths['/search']['get']['parameters']['query']>
export type WarehouseCheck = Schemas['WarehouseCheckResponse']
export type VehicleOptionsResponse = Schemas['VehicleOptionsResponse']
export type SuggestionsResponse = Schemas['SuggestionsResponse']
/** RFC 9457 problem details. A 503 also has `code` and `retryable`. */
export type Problem = Schemas['ProblemResponse']
