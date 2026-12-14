// The vehicle a shopper searches for, and the small rules about it. Plain TypeScript, no Vue.

/** The vehicle part of a search. All empty means no vehicle. */
export interface Vehicle {
  make: string
  model: string
  year: string
  engine: string
}

export const emptyVehicle = (): Vehicle => ({ make: '', model: '', year: '', engine: '' })

export const hasVehicle = (v: Vehicle): boolean => !!(v.make || v.model || v.year || v.engine)

/** For example "2015 Honda Civic 1.8L I4". */
export const vehicleLabel = (v: Vehicle): string =>
  [v.year, v.make, v.model, v.engine].filter(Boolean).join(' ')

/** A model year is four digits, or empty. */
export const isValidYear = (value: string): boolean => value === '' || /^\d{4}$/.test(value)

/** Keeps digits only, at most four. Used while the shopper types. */
export const sanitizeYear = (value: string): string => value.replace(/\D/g, '').slice(0, 4)
