// Shapes of the API responses (see API/README.md, "Endpoints"). Written by hand for now;
// generating them from an OpenAPI file is on the list in AGENTS.md.

export interface SearchItem {
  skuCode: string
  name: string
  /** The name with matches in <mark> tags. The API escapes the rest of the text. */
  highlightedName: string
  snippet?: string
  brand: string
  brandType: 'OEM' | 'AFTERMARKET'
  category: string
  price: number
  onHand: number
  inStock: boolean
  interchangeGroupId: number
  /** The part fits any vehicle. */
  universal: boolean
}

export interface FacetValue {
  value: string
  count: number
}

export interface Facet {
  name: 'category' | 'brand' | 'brand_type' | 'price'
  values: FacetValue[]
}

export interface SearchResponse {
  total: number
  page: number
  pageSize: number
  items: SearchItem[]
  facets: Facet[]
}

export interface WarehouseCheck {
  skuCode: string
  name: string
  warehouse: number
}

/** RFC 9457 problem details. A 503 also has `code` and `retryable`. */
export interface Problem {
  type?: string
  title?: string
  status?: number
  detail?: string
  code?: string
  retryable?: boolean
}
