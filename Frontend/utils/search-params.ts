// Everything about the search URL and its parameters, kept free of Vue so it is easy to test.
// The page URL is the single source of truth: /search?q=pads&make=Honda&year=2015&brand=...
import type { LocationQuery, LocationQueryValue } from 'vue-router'
import type { SearchQuery } from '~/types/api'
import { isValidYear } from '~/utils/vehicle'
import type { Vehicle } from '~/utils/vehicle'

export interface SearchParams extends Vehicle {
  q: string
  category: string[]
  brand: string[]
  brandType: string[]
  /** The key of one of PRICE_BUCKETS, or empty. */
  price: string
  sort: string
  page: number
}

export const PAGE_SIZE = 20

// The API rejects more than this many characters of text, and results after this position.
export const MAX_TEXT_LENGTH = 200
export const MAX_PAGEABLE_RESULTS = 10_000

/** The pages the API will return: all of them, up to its limit of 10,000 results. */
export function pageCount(total: number): number {
  return Math.max(1, Math.min(Math.ceil(total / PAGE_SIZE), Math.floor(MAX_PAGEABLE_RESULTS / PAGE_SIZE)))
}

export const SORTS = [
  { value: 'relevance', label: 'Best match' },
  { value: 'price-asc', label: 'Price: low to high' },
  { value: 'price-desc', label: 'Price: high to low' },
] as const

// The keys match the price facet of the API. The API counts a bucket as from <= price < to,
// and prices have two decimals, so "to" becomes a maximum of one cent less.
export const PRICE_BUCKETS = [
  { key: 'under-25', label: 'Under $25', maxPrice: 24.99 },
  { key: '25-50', label: '$25 to $50', minPrice: 25, maxPrice: 49.99 },
  { key: '50-100', label: '$50 to $100', minPrice: 50, maxPrice: 99.99 },
  { key: '100-200', label: '$100 to $200', minPrice: 100, maxPrice: 199.99 },
  { key: '200-and-over', label: '$200 and over', minPrice: 200 },
] as const

type QueryValue = LocationQueryValue | LocationQueryValue[] | undefined

const one = (value: QueryValue): string => (Array.isArray(value) ? value[0] : value) ?? ''

const many = (value: QueryValue): string[] =>
  (Array.isArray(value) ? value : [value]).filter((v): v is string => !!v)

export function paramsFromRoute(query: LocationQuery): SearchParams {
  const year = one(query.year)
  const page = Number.parseInt(one(query.page), 10)
  const sort = one(query.sort)
  const price = one(query.price)
  return {
    q: one(query.q).trim(),
    make: one(query.make).trim(),
    model: one(query.model).trim(),
    year: isValidYear(year) ? year : '',
    engine: one(query.engine).trim(),
    category: many(query.category),
    brand: many(query.brand),
    brandType: many(query.brandType),
    price: PRICE_BUCKETS.some(b => b.key === price) ? price : '',
    sort: SORTS.some(s => s.value === sort) ? sort : 'relevance',
    page: page >= 1 ? page : 1,
  }
}

/** The URL query for a set of parameters. Empty values are left out to keep URLs short. */
export function routeQueryFromParams(p: SearchParams): Record<string, string | string[]> {
  const query: Record<string, string | string[]> = {}
  for (const key of ['q', 'make', 'model', 'year', 'engine', 'price'] as const) {
    if (p[key]) query[key] = p[key]
  }
  for (const key of ['category', 'brand', 'brandType'] as const) {
    if (p[key].length) query[key] = p[key]
  }
  if (p.sort !== 'relevance') query.sort = p.sort
  if (p.page > 1) query.page = String(p.page)
  return query
}

/** The query the API understands. Its type is checked against the API description. */
export function apiQueryFromParams(p: SearchParams): SearchQuery {
  const query: SearchQuery = { pageSize: PAGE_SIZE }
  if (p.q) query.q = p.q
  if (p.make) query.make = p.make
  if (p.model) query.model = p.model
  if (p.year) query.year = Number(p.year)
  if (p.engine) query.engine = p.engine
  if (p.category.length) query.category = p.category
  if (p.brand.length) query.brand = p.brand
  if (p.brandType.length) query.brandType = p.brandType
  const bucket = PRICE_BUCKETS.find(b => b.key === p.price)
  if (bucket && 'minPrice' in bucket) query.minPrice = bucket.minPrice
  if (bucket && 'maxPrice' in bucket) query.maxPrice = bucket.maxPrice
  if (p.sort !== 'relevance') query.sort = p.sort
  if (p.page > 1) query.page = p.page
  return query
}
