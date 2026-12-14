import { describe, expect, it } from 'vitest'
import {
  PAGE_SIZE,
  PRICE_BUCKETS,
  apiQueryFromParams,
  brandTypeLabel,
  emptyVehicle,
  formatPrice,
  hasVehicle,
  isValidYear,
  paramsFromRoute,
  routeQueryFromParams,
  sanitizeYear,
  toggled,
  vehicleLabel,
} from '~/utils/search'
import type { SearchParams } from '~/utils/search'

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

describe('year helpers', () => {
  it('accepts an empty year or four digits only', () => {
    expect(isValidYear('')).toBe(true)
    expect(isValidYear('2015')).toBe(true)
    expect(isValidYear('201')).toBe(false)
    expect(isValidYear('20155')).toBe(false)
    expect(isValidYear('20a5')).toBe(false)
  })

  it('keeps digits only, at most four', () => {
    expect(sanitizeYear('20a1-5x9')).toBe('2015')
    expect(sanitizeYear('')).toBe('')
  })
})

describe('vehicle helpers', () => {
  it('knows when there is no vehicle', () => {
    expect(hasVehicle(emptyVehicle())).toBe(false)
    expect(hasVehicle({ ...emptyVehicle(), year: '2015' })).toBe(true)
  })

  it('writes a label from the parts that are set', () => {
    expect(vehicleLabel({ year: '2015', make: 'Honda', model: 'Civic', engine: '1.8L I4' })).toBe('2015 Honda Civic 1.8L I4')
    expect(vehicleLabel({ year: '', make: 'Honda', model: '', engine: '' })).toBe('Honda')
    expect(vehicleLabel(emptyVehicle())).toBe('')
  })
})

describe('small helpers', () => {
  it('toggles a value in a list without changing the list', () => {
    const list = ['a', 'b']
    expect(toggled(list, 'c')).toEqual(['a', 'b', 'c'])
    expect(toggled(list, 'a')).toEqual(['b'])
    expect(list).toEqual(['a', 'b'])
  })

  it('formats a price in dollars', () => {
    expect(formatPrice(1234.5)).toBe('$1,234.50')
    expect(formatPrice(0)).toBe('$0.00')
  })

  it('labels the brand type', () => {
    expect(brandTypeLabel('OEM')).toBe('OEM')
    expect(brandTypeLabel('AFTERMARKET')).toBe('Aftermarket')
  })
})
