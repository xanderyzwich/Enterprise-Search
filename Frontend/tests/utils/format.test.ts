import { describe, expect, it } from 'vitest'
import { brandTypeLabel, formatPrice } from '~/utils/format'

describe('format', () => {
  it('formats a price in dollars', () => {
    expect(formatPrice(1234.5)).toBe('$1,234.50')
    expect(formatPrice(0)).toBe('$0.00')
  })

  it('labels the brand type', () => {
    expect(brandTypeLabel('OEM')).toBe('OEM')
    expect(brandTypeLabel('AFTERMARKET')).toBe('Aftermarket')
  })
})
