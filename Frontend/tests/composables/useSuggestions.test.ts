import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { ref } from 'vue'
import { useSuggestions } from '~/composables/useSuggestions'
import { api } from '~/api/client'
import { deferred, failure, ok } from '../helpers/api'

vi.mock('~/api/client', async (importOriginal) => {
  const actual = await importOriginal<typeof import('~/api/client')>()
  return { ...actual, api: { GET: vi.fn() } }
})
const get = vi.mocked(api.GET) as unknown as ReturnType<typeof vi.fn>

const answer = (...texts: string[]) => ok({ suggestions: texts.map(text => ({ type: 'CATEGORY', text })) })
const pause = (ms = 100) => vi.advanceTimersByTimeAsync(ms)

describe('useSuggestions', () => {
  beforeEach(() => {
    get.mockReset()
    vi.useFakeTimers()
  })
  afterEach(() => vi.useRealTimers())

  it('asks nothing for text shorter than two characters', async () => {
    const text = ref('')
    const { suggestions } = useSuggestions(text)
    text.value = 'b'
    await pause()
    expect(get).not.toHaveBeenCalled()
    expect(suggestions.value).toEqual([])
  })

  it('waits for a pause in typing, then asks once for the text as typed', async () => {
    get.mockResolvedValue(answer('Brake Pads'))
    const text = ref('')
    const { suggestions } = useSuggestions(text)
    for (const typed of ['br', 'bra', ' brak ']) {
      text.value = typed
      await pause(40)
    }
    expect(get).not.toHaveBeenCalled()
    await pause(100)
    expect(get).toHaveBeenCalledTimes(1)
    expect(get.mock.calls[0]?.[1].params.query).toEqual({ q: 'brak' })
    expect(suggestions.value.map(s => s.text)).toEqual(['Brake Pads'])
  })

  it('ignores a slow answer for text that is no longer in the box', async () => {
    const slow = deferred<ReturnType<typeof answer>>()
    get.mockReturnValueOnce(slow.promise).mockResolvedValueOnce(answer('Rotors'))
    const text = ref('')
    const { suggestions } = useSuggestions(text)
    text.value = 'br'
    await pause()
    text.value = 'ro'
    await pause()
    slow.resolve(answer('Brake Pads'))
    await pause(0)
    expect(suggestions.value.map(s => s.text)).toEqual(['Rotors'])
  })

  it('cancels the request for the old text', async () => {
    get.mockReturnValue(deferred().promise)
    const text = ref('')
    useSuggestions(text)
    text.value = 'br'
    await pause()
    const firstSignal: AbortSignal = get.mock.calls[0]?.[1].signal
    text.value = 'bra'
    await pause()
    expect(firstSignal.aborted).toBe(true)
  })

  it('shows no suggestions when the API fails, and when the text gets short again', async () => {
    get.mockResolvedValueOnce(answer('Brake Pads')).mockResolvedValueOnce(failure(503))
    const text = ref('')
    const { suggestions } = useSuggestions(text)
    text.value = 'br'
    await pause()
    expect(suggestions.value).toHaveLength(1)
    text.value = 'bra'
    await pause()
    expect(suggestions.value).toEqual([])
    text.value = 'b'
    await pause()
    expect(suggestions.value).toEqual([])
  })
})
