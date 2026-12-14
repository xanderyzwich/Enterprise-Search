import { beforeEach, describe, expect, it, vi } from 'vitest'
import { useWarehouseCheck } from '~/composables/useWarehouseCheck'
import { api } from '~/api/client'
import { deferred, failure, ok, stockOf } from '../helpers/api'

vi.mock('~/api/client', async (importOriginal) => {
  const actual = await importOriginal<typeof import('~/api/client')>()
  return { ...actual, api: { GET: vi.fn() } }
})
const get = vi.mocked(api.GET) as unknown as ReturnType<typeof vi.fn>

const stock = (skuCode: string, warehouse: number) => ok(stockOf(skuCode, warehouse))

describe('useWarehouseCheck', () => {
  beforeEach(() => get.mockReset())

  it('loads the count of a part by its code', async () => {
    get.mockResolvedValue(stock('HON-BP-1', 7))
    const check = useWarehouseCheck()
    const done = check.load('HON-BP-1')
    expect(check.state.value).toBe('loading')
    await done
    expect(get).toHaveBeenCalledWith('/sku/warehouse-check/{code}', { params: { path: { code: 'HON-BP-1' } } })
    expect(check.state.value).toBe('ready')
    expect(check.stock.value?.warehouse).toBe(7)
  })

  it('shows the detail of the API problem', async () => {
    get.mockResolvedValue(failure(503, { detail: 'The catalog is not available. Try again.' }))
    const check = useWarehouseCheck()
    await check.load('HON-BP-1')
    expect(check.state.value).toBe('error')
    expect(check.message.value).toBe('The catalog is not available. Try again.')
  })

  it('shows a plain message when there is no problem body or no connection', async () => {
    get.mockResolvedValueOnce(failure(500)).mockRejectedValueOnce(new TypeError('Failed to fetch'))
    const check = useWarehouseCheck()
    await check.load('A')
    expect(check.message.value).toBe('The warehouse count could not be loaded.')
    await check.load('B')
    expect(check.state.value).toBe('error')
    expect(check.message.value).toBe('The warehouse count could not be loaded.')
  })

  it('can try again after an error', async () => {
    get.mockResolvedValueOnce(failure(503)).mockResolvedValueOnce(stock('A', 3))
    const check = useWarehouseCheck()
    await check.load('A')
    expect(check.state.value).toBe('error')
    await check.load('A')
    expect(check.state.value).toBe('ready')
  })

  it('ignores the answer for a part that was replaced by another request', async () => {
    const slow = deferred<ReturnType<typeof stock>>()
    get.mockReturnValueOnce(slow.promise).mockResolvedValueOnce(stock('B', 2))
    const check = useWarehouseCheck()
    const first = check.load('A')
    await check.load('B')
    slow.resolve(stock('A', 99))
    await first
    expect(check.stock.value?.skuCode).toBe('B')
  })
})
