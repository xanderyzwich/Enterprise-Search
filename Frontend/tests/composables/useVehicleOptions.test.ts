import { beforeEach, describe, expect, it, vi } from 'vitest'
import { nextTick, ref } from 'vue'
import { useVehicleOptions } from '~/composables/useVehicleOptions'
import { api } from '~/api/client'
import type { Vehicle } from '~/utils/vehicle'
import { deferred, failure, ok } from '../helpers/api'

vi.mock('~/api/client', async (importOriginal) => {
  const actual = await importOriginal<typeof import('~/api/client')>()
  return { ...actual, api: { GET: vi.fn() } }
})
const get = vi.mocked(api.GET) as unknown as ReturnType<typeof vi.fn>

const settle = async () => { for (let i = 0; i < 5; i++) await nextTick() }
const noVehicle = (): Vehicle => ({ make: '', model: '', year: '', engine: '' })
const lists = (makes: string[] = [], models: string[] = [], engines: string[] = []) => ({ makes, models, engines })
const queryOf = (call: number) => get.mock.calls[call]?.[1].params.query

describe('useVehicleOptions', () => {
  beforeEach(() => get.mockReset())

  it('loads the lists when it starts, with no choices', async () => {
    get.mockResolvedValue(ok(lists(['Honda', 'Toyota'])))
    const { options, loaded } = useVehicleOptions(ref(noVehicle()))
    await settle()
    expect(get).toHaveBeenCalledWith('/vehicle/options', expect.anything())
    expect(queryOf(0)).toEqual({ make: undefined, model: undefined, year: undefined })
    expect(options.value.makes).toEqual(['Honda', 'Toyota'])
    expect(loaded.value).toBe(true)
  })

  it('asks again with the make, the model and a complete year as a number', async () => {
    get.mockResolvedValue(ok(lists(['Honda'], ['Civic'], ['1.8L I4'])))
    const vehicle = ref(noVehicle())
    useVehicleOptions(vehicle)
    await settle()
    vehicle.value = { make: 'Honda', model: 'Civic', year: '2015', engine: '' }
    await settle()
    expect(queryOf(1)).toEqual({ make: 'Honda', model: 'Civic', year: 2015 })
  })

  it('does not narrow by a year that is not complete', async () => {
    get.mockResolvedValue(ok(lists(['Honda'])))
    useVehicleOptions(ref({ ...noVehicle(), year: '20' }))
    await settle()
    expect(queryOf(0).year).toBeUndefined()
  })

  it('uses the newest answer when answers arrive out of order', async () => {
    const first = deferred<ReturnType<typeof ok>>()
    const second = deferred<ReturnType<typeof ok>>()
    get.mockReturnValueOnce(first.promise).mockReturnValueOnce(second.promise)
    const vehicle = ref(noVehicle())
    const { options } = useVehicleOptions(vehicle)
    vehicle.value = { ...noVehicle(), make: 'Honda' }
    await settle()
    second.resolve(ok(lists(['Honda'], ['Civic'])))
    await settle()
    first.resolve(ok(lists(['Honda', 'Toyota'])))
    await settle()
    expect(options.value).toEqual(lists(['Honda'], ['Civic']))
  })

  it('empties the lists below a changed choice at once, before the new answer', async () => {
    get.mockResolvedValueOnce(ok(lists(['Honda', 'Toyota'], ['Civic'], ['1.8L I4'])))
    const vehicle = ref({ make: 'Honda', model: 'Civic', year: '', engine: '1.8L I4' })
    const { options } = useVehicleOptions(vehicle)
    await settle()
    get.mockReturnValueOnce(deferred().promise)
    vehicle.value = { make: 'Toyota', model: '', year: '', engine: '' }
    await settle()
    expect(options.value.makes).toEqual(['Honda', 'Toyota'])
    expect(options.value.models).toEqual([])
    expect(options.value.engines).toEqual([])
  })

  it('clears a choice that is not in the lists it gets', async () => {
    get.mockResolvedValue(ok(lists(['Honda'], ['Civic'], [])))
    const vehicle = ref({ make: 'Honda', model: 'Camry', year: '2015', engine: '' })
    useVehicleOptions(vehicle)
    await settle()
    expect(vehicle.value).toEqual({ make: 'Honda', model: '', year: '2015', engine: '' })
  })

  it('says it failed when the API answers with an error, and recovers on the next answer', async () => {
    get.mockResolvedValueOnce(failure(503, { title: 'Unavailable' }))
    const vehicle = ref(noVehicle())
    const { failed, loaded } = useVehicleOptions(vehicle)
    await settle()
    expect(failed.value).toBe(true)
    expect(loaded.value).toBe(false)
    get.mockResolvedValueOnce(ok(lists(['Honda'])))
    vehicle.value = { ...noVehicle(), make: 'Honda' }
    await settle()
    expect(failed.value).toBe(false)
  })

  it('says it failed when the connection fails', async () => {
    get.mockRejectedValueOnce(new TypeError('Failed to fetch'))
    const { failed } = useVehicleOptions(ref(noVehicle()))
    await settle()
    expect(failed.value).toBe(true)
  })
})
