// The vehicle a shopper searches for, and the small rules about it. Plain TypeScript, no Vue.
import type { VehicleOptionsResponse } from '~/types/api'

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

/**
 * The vehicle with every choice that is not in its list cleared, and the choices below a cleared
 * one too. For example a typed URL, or a year that has no such car. The lists are top down:
 * the makes, then the models of the make, then the engines of the make and model.
 */
export function fitVehicleToOptions(vehicle: Vehicle, options: VehicleOptionsResponse): Vehicle {
  const v = { ...vehicle }
  if (v.make && !options.makes.includes(v.make)) v.make = ''
  if (!v.make) v.model = ''
  if (v.model && !options.models.includes(v.model)) v.model = ''
  if (!v.model) v.engine = ''
  if (v.engine && !options.engines.includes(v.engine)) v.engine = ''
  return v
}
