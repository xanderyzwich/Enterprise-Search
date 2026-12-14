import { describe, expect, it } from 'vitest'
import { chipsFor, toggled } from '~/utils/filters'
import { paramsFromRoute } from '~/utils/search-params'

describe('toggled', () => {
  it('adds or removes a value without changing the list', () => {
    const list = ['a', 'b']
    expect(toggled(list, 'c')).toEqual(['a', 'b', 'c'])
    expect(toggled(list, 'a')).toEqual(['b'])
    expect(list).toEqual(['a', 'b'])
  })
})

describe('chipsFor', () => {
  const params = (query: Record<string, string | string[]>) => paramsFromRoute(query)

  it('has no chips when nothing is chosen', () => {
    expect(chipsFor(params({}))).toEqual([])
  })

  it('has a chip for each chosen value, in the order category, brand, brand type, price', () => {
    const chips = chipsFor(params({ category: ['Brakes', 'Filters'], brand: 'ACME', brandType: 'OEM', price: '25-50' }))
    expect(chips.map(c => c.label)).toEqual(['Brakes', 'Filters', 'ACME', 'OEM', '$25 to $50'])
  })

  it('shows the brand type in words', () => {
    expect(chipsFor(params({ brandType: 'AFTERMARKET' }))[0]?.label).toBe('Aftermarket')
  })

  it('has a patch that removes only that value', () => {
    const chips = chipsFor(params({ category: ['Brakes', 'Filters'], brand: 'ACME' }))
    expect(chips[0]?.patch).toEqual({ category: ['Filters'] })
    expect(chips[2]?.patch).toEqual({ brand: [] })
  })

  it('has a patch that clears the price range', () => {
    expect(chipsFor(params({ price: '25-50' }))[0]?.patch).toEqual({ price: '' })
  })
})
