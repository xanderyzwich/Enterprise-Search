import { describe, expect, it } from 'vitest'
import { emptyVehicle, hasVehicle, isValidYear, sanitizeYear, vehicleLabel } from '~/utils/vehicle'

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
