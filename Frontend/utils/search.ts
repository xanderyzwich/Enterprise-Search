// Everything about the search URL and its parameters, kept free of Vue so it is easy to test.
// The page URL is the single source of truth: /search?q=pads&make=Honda&year=2015&brand=...
import type { LocationQuery, LocationQueryValue } from 'vue-router'

export interface SearchParams {
  q: string
  make: string
  model: string
  year: string
  engine: string
  category: string[]
  brand: string[]
  brandType: string[]
  /** The key of one of PRICE_BUCKETS, or empty. */
  price: string
  sort: string
  page: number
}

export const PAGE_SIZE = 20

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

/** A model year is four digits, or empty. */
export const isValidYear = (value: string): boolean => value === '' || /^\d{4}$/.test(value)

/** Keeps digits only, at most four. Used while the shopper types. */
export const sanitizeYear = (value: string): string => value.replace(/\D/g, '').slice(0, 4)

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

/** The query string the API understands. */
export function apiQueryFromParams(p: SearchParams): Record<string, string | number | string[]> {
  const query: Record<string, string | number | string[]> = {
    ...routeQueryFromParams({ ...p, price: '' }),
    pageSize: PAGE_SIZE,
  }
  const bucket = PRICE_BUCKETS.find(b => b.key === p.price)
  if (bucket) {
    if ('minPrice' in bucket) query.minPrice = bucket.minPrice
    if ('maxPrice' in bucket) query.maxPrice = bucket.maxPrice
  }
  return query
}

/** The vehicle part of the search. All empty means no vehicle. */
export type Vehicle = Pick<SearchParams, 'make' | 'model' | 'year' | 'engine'>

export const emptyVehicle = (): Vehicle => ({ make: '', model: '', year: '', engine: '' })

export const hasVehicle = (p: Pick<SearchParams, 'make' | 'model' | 'year' | 'engine'>): boolean =>
  !!(p.make || p.model || p.year || p.engine)

/** For example "2015 Honda Civic 1.8L I4". */
export const vehicleLabel = (p: Pick<SearchParams, 'make' | 'model' | 'year' | 'engine'>): string =>
  [p.year, p.make, p.model, p.engine].filter(Boolean).join(' ')

export const formatPrice = (value: number): string =>
  new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD' }).format(value)

export const toggled = (list: string[], value: string): string[] =>
  list.includes(value) ? list.filter(v => v !== value) : [...list, value]

export const brandTypeLabel = (value: string): string => (value === 'OEM' ? 'OEM' : 'Aftermarket')
