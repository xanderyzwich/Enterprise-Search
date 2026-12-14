import { describe, expect, it } from 'vitest'
import { emptyVehicle, fitVehicleToOptions, hasVehicle, isValidYear, sanitizeYear, vehicleLabel } from '~/utils/vehicle'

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

describe('fitVehicleToOptions', () => {
  const options = { makes: ['Honda', 'Toyota'], models: ['Civic', 'Accord'], engines: ['1.8L I4'] }
  const vehicle = { make: 'Honda', model: 'Civic', year: '2015', engine: '1.8L I4' }

  it('keeps a vehicle whose choices are all in the lists', () => {
    expect(fitVehicleToOptions(vehicle, options)).toEqual(vehicle)
  })

  it('clears a make that is not in the list, and everything below it', () => {
    expect(fitVehicleToOptions({ ...vehicle, make: 'Ford' }, options)).toEqual({ make: '', model: '', year: '2015', engine: '' })
  })

  it('clears a model that is not in the list, and the engine below it', () => {
    expect(fitVehicleToOptions({ ...vehicle, model: 'Camry' }, options)).toEqual({ make: 'Honda', model: '', year: '2015', engine: '' })
  })

  it('clears an engine that is not in the list and keeps the rest', () => {
    expect(fitVehicleToOptions({ ...vehicle, engine: '5.0L V8' }, options)).toEqual({ ...vehicle, engine: '' })
  })

  it('never keeps a model or engine without the choice above it', () => {
    expect(fitVehicleToOptions({ make: '', model: 'Civic', year: '', engine: '1.8L I4' }, options)).toEqual(emptyVehicle())
  })

  it('does not change the year or the vehicle it was given', () => {
    const given = { ...vehicle, make: 'Ford' }
    fitVehicleToOptions(given, options)
    expect(given.make).toBe('Ford')
  })
})
