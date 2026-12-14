import { describe, expect, it } from 'vitest'
import { ApiError, describeFailure, unwrap } from '~/api/client'
import { failure, ok, searchResponse } from '../helpers/api'

// What unwrap throws for an error answer.
const thrownBy = (answer: ReturnType<typeof failure>) =>
  unwrap<unknown>(Promise.resolve(answer)).then(() => { throw new Error('unwrap did not throw') }, (e: unknown) => e as ApiError)

describe('unwrap', () => {
  it('gives the data of a successful answer', async () => {
    expect(await unwrap(Promise.resolve(ok(searchResponse({ total: 3 }))))).toEqual(searchResponse({ total: 3 }))
  })

  it('throws an ApiError with the status and the problem for an error answer', async () => {
    const problem = { title: 'Search is unavailable', detail: 'Try again.', retryable: true }
    const thrown = await thrownBy(failure(503, problem))
    expect(thrown).toBeInstanceOf(ApiError)
    expect(thrown.status).toBe(503)
    expect(thrown.problem).toEqual(problem)
    expect(thrown.message).toBe('Try again.')
  })

  it('throws an ApiError without a problem when the answer has no body', async () => {
    const thrown = await thrownBy(failure(500))
    expect(thrown).toBeInstanceOf(ApiError)
    expect(thrown.problem).toBeUndefined()
    expect(thrown.message).toContain('500')
  })

  it('does not wrap a failed connection', async () => {
    const down = new TypeError('Failed to fetch')
    await expect(unwrap(Promise.reject(down))).rejects.toBe(down)
  })
})

describe('describeFailure', () => {
  const problem = { title: 'Search is unavailable', retryable: true }

  it('reads an ApiError directly', () => {
    expect(describeFailure(new ApiError(503, problem))).toEqual({ status: 503, problem })
  })

  it('finds an ApiError that Nuxt kept as the cause of its own error', () => {
    const wrapped = Object.assign(new Error('wrapped'), { cause: new ApiError(503, problem) })
    expect(describeFailure(wrapped)).toEqual({ status: 503, problem })
  })

  it('has neither a status nor a problem for a failed connection or anything else', () => {
    expect(describeFailure(new TypeError('Failed to fetch'))).toEqual({})
    expect(describeFailure(undefined)).toEqual({})
    expect(describeFailure('text')).toEqual({})
  })
})
