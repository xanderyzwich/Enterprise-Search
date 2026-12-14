// Helpers for tests of code that calls the API client. The client itself is replaced in each test
// file with vi.mock('~/api/client'); these build the answers it gives.

/** A successful answer. */
export const ok = <T>(data: T) => ({ data, response: new Response(null, { status: 200 }) })

/** An error answer. `problem` is the body, for example a 503 problem with a detail. */
export const failure = (status: number, problem?: Record<string, unknown>) => ({
  error: problem,
  response: new Response(null, { status }),
})

/** A promise that the test finishes by hand, to control the order of the answers. */
export function deferred<T>() {
  let resolve!: (value: T) => void
  const promise = new Promise<T>((r) => { resolve = r })
  return { promise, resolve }
}
