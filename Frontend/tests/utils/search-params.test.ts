import { describe, expect, it } from 'vitest'
import {
  PAGE_SIZE,
  pageCount,
  PRICE_BUCKETS,
  apiQueryFromParams,
  paramsFromRoute,
  routeQueryFromParams,
} from '~/utils/search-params'
import type { SearchParams } from '~/utils/search-params'

const defaults: SearchParams = {
  q: '', make: '', model: '', year: '', engine: '',
  category: [], brand: [], brandType: [], price: '', sort: 'relevance', page: 1,
}

describe('paramsFromRoute', () => {
  it('gives the defaults for an empty URL', () => {
    expect(paramsFromRoute({})).toEqual(defaults)
  })

  it('reads text, vehicle and list values, and trims the text', () => {
    const params = paramsFromRoute({
      q: '  brake pads ', make: 'Honda ', model: 'Civic', year: '2015', engine: '1.8L I4',
      category: ['Brakes', 'Rotors'], brand: 'Calloway Parts', brandType: ['OEM'],
    })
    expect(params).toMatchObject({
      q: 'brake pads', make: 'Honda', model: 'Civic', year: '2015', engine: '1.8L I4',
      category: ['Brakes', 'Rotors'], brand: ['Calloway Parts'], brandType: ['OEM'],
    })
  })

  it('uses the first value when a single value is repeated', () => {
    expect(paramsFromRoute({ q: ['first', 'second'] }).q).toBe('first')
  })

  it('drops empty list values', () => {
    expect(paramsFromRoute({ brand: ['', null, 'ACME'] }).brand).toEqual(['ACME'])
  })

  it('ignores a year that is not four digits', () => {
    expect(paramsFromRoute({ year: '15' }).year).toBe('')
    expect(paramsFromRoute({ year: 'abcd' }).year).toBe('')
  })

  it('ignores an unknown sort or price', () => {
    expect(paramsFromRoute({ sort: 'cheapest', price: 'free' })).toMatchObject({ sort: 'relevance', price: '' })
  })

  it('keeps a known sort and price', () => {
    expect(paramsFromRoute({ sort: 'price-asc', price: '25-50' })).toMatchObject({ sort: 'price-asc', price: '25-50' })
  })

  it('falls back to page 1 for a page below 1 or not a number', () => {
    expect(paramsFromRoute({ page: '0' }).page).toBe(1)
    expect(paramsFromRoute({ page: '-3' }).page).toBe(1)
    expect(paramsFromRoute({ page: 'two' }).page).toBe(1)
    expect(paramsFromRoute({ page: '3' }).page).toBe(3)
  })
})

describe('routeQueryFromParams', () => {
  it('leaves out empty values to keep the URL short', () => {
    expect(routeQueryFromParams(defaults)).toEqual({})
  })

  it('writes only what is set', () => {
    const query = routeQueryFromParams({ ...defaults, q: 'pads', category: ['Brakes'], sort: 'price-desc', page: 2 })
    expect(query).toEqual({ q: 'pads', category: ['Brakes'], sort: 'price-desc', page: '2' })
  })

  it('does not write page 1 or the default sort', () => {
    const query = routeQueryFromParams({ ...defaults, q: 'pads', page: 1, sort: 'relevance' })
    expect(query).not.toHaveProperty('page')
    expect(query).not.toHaveProperty('sort')
  })

  it('round-trips through paramsFromRoute', () => {
    const params: SearchParams = {
      q: 'pads', make: 'Honda', model: 'Civic', year: '2015', engine: '1.8L I4',
      category: ['Brakes'], brand: ['ACME', 'Other'], brandType: ['OEM'], price: '50-100', sort: 'price-asc', page: 4,
    }
    expect(paramsFromRoute(routeQueryFromParams(params))).toEqual(params)
  })
})

describe('apiQueryFromParams', () => {
  it('always asks for a full page', () => {
    expect(apiQueryFromParams(defaults)).toEqual({ pageSize: PAGE_SIZE })
  })

  it('sends the year as a number, as the API describes it', () => {
    expect(apiQueryFromParams({ ...defaults, year: '2015' })).toMatchObject({ year: 2015 })
  })

  it('sends every set value, and the page only after the first', () => {
    const query = apiQueryFromParams({
      ...defaults, q: 'pads', make: 'Honda', model: 'Civic', year: '2015', engine: '1.8L I4',
      category: ['Brakes'], brand: ['ACME'], brandType: ['OEM'], sort: 'price-asc', page: 3,
    })
    expect(query).toEqual({
      q: 'pads', make: 'Honda', model: 'Civic', year: 2015, engine: '1.8L I4',
      category: ['Brakes'], brand: ['ACME'], brandType: ['OEM'], sort: 'price-asc', page: 3, pageSize: PAGE_SIZE,
    })
    expect(apiQueryFromParams({ ...defaults, page: 1 })).not.toHaveProperty('page')
  })

  it('turns a price bucket into a minimum and a maximum', () => {
    expect(apiQueryFromParams({ ...defaults, price: '25-50' })).toMatchObject({ minPrice: 25, maxPrice: 49.99 })
  })

  it('has no minimum for the lowest bucket and no maximum for the highest', () => {
    const low = apiQueryFromParams({ ...defaults, price: 'under-25' })
    const high = apiQueryFromParams({ ...defaults, price: '200-and-over' })
    expect(low).toMatchObject({ maxPrice: 24.99 })
    expect(low).not.toHaveProperty('minPrice')
    expect(high).toMatchObject({ minPrice: 200 })
    expect(high).not.toHaveProperty('maxPrice')
  })

  it('does not send the bucket key itself', () => {
    expect(apiQueryFromParams({ ...defaults, price: '25-50' })).not.toHaveProperty('price')
  })

  it('has a bucket for every key it can read from a URL', () => {
    for (const bucket of PRICE_BUCKETS) {
      expect(paramsFromRoute({ price: bucket.key }).price).toBe(bucket.key)
    }
  })
})

describe('pageCount', () => {
  it('is at least one page, also with no results', () => {
    expect(pageCount(0)).toBe(1)
    expect(pageCount(1)).toBe(1)
  })

  it('rounds up', () => {
    expect(pageCount(PAGE_SIZE)).toBe(1)
    expect(pageCount(PAGE_SIZE + 1)).toBe(2)
  })

  it('stops at the last page the API returns (10,000 results)', () => {
    expect(pageCount(10_000)).toBe(500)
    expect(pageCount(35_600)).toBe(500)
  })
})
