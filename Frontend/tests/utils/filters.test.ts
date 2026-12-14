import { describe, expect, it } from 'vitest'
import { toggled } from '~/utils/filters'

describe('toggled', () => {
  it('adds or removes a value without changing the list', () => {
    const list = ['a', 'b']
    expect(toggled(list, 'c')).toEqual(['a', 'b', 'c'])
    expect(toggled(list, 'a')).toEqual(['b'])
    expect(list).toEqual(['a', 'b'])
  })
})
