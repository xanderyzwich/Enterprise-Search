// The only place that knows how to call the API. The client is typed from the OpenAPI description
// (types/api.generated.ts), so a wrong path, parameter name or parameter type is a compile error.
// The browser calls /api/...; the Nuxt dev server and nginx remove the /api prefix.
import createClient from 'openapi-fetch'
import type { paths } from '~/types/api.generated'
import type { Problem } from '~/types/api'

export const api = createClient<paths>({ baseUrl: '/api' })

/** The API answered with an error. `problem` is the RFC 9457 body when there is one. */
export class ApiError extends Error {
  readonly status: number
  readonly problem?: Problem

  constructor(status: number, problem?: Problem) {
    super(problem?.detail ?? `The API answered with status ${status}.`)
    this.name = 'ApiError'
    this.status = status
    this.problem = problem
  }
}

/**
 * What went wrong, from anything a request can throw. Nuxt wraps an error thrown in a data fetch
 * and keeps the first one as `cause`, so the cause chain is followed. A failed connection has
 * neither a status nor a problem.
 */
export function describeFailure(error: unknown): { status?: number, problem?: Problem } {
  let current: unknown = error
  for (let depth = 0; depth < 3 && current; depth++) {
    if (current instanceof ApiError) return { status: current.status, problem: current.problem }
    current = (current as { cause?: unknown }).cause
  }
  return {}
}

interface Result<T> {
  data?: T
  error?: unknown
  response: Response
}

const isProblem = (value: unknown): value is Problem => typeof value === 'object' && value !== null

/**
 * The data of a response, or an ApiError for an error response. A network failure is not wrapped:
 * it is thrown as it is, and has no status.
 */
export async function unwrap<T>(request: Promise<Result<T>>): Promise<T> {
  const { data, error, response } = await request
  if (error !== undefined || data === undefined) {
    throw new ApiError(response.status, isProblem(error) ? error : undefined)
  }
  return data
}
