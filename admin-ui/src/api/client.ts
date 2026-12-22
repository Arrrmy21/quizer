export interface FieldError {
  field: string
  message: string
}

export class ApiError extends Error {
  readonly status: number
  readonly fieldErrors: FieldError[]

  constructor(status: number, message: string, fieldErrors: FieldError[] = []) {
    super(message)
    this.name = 'ApiError'
    this.status = status
    this.fieldErrors = fieldErrors
  }
}

// The backend rejects admin requests without this header (CSRF protection, ADR-0006).
const BASE_HEADERS: Record<string, string> = {
  Accept: 'application/json',
  'X-Requested-With': 'XMLHttpRequest',
}

interface ProblemDetail {
  title?: string
  detail?: string
  errors?: FieldError[]
}

export async function request<T>(method: string, path: string, body?: unknown): Promise<T> {
  const headers = body === undefined ? BASE_HEADERS : { ...BASE_HEADERS, 'Content-Type': 'application/json' }
  const response = await fetch(path, {
    method,
    headers,
    body: body === undefined ? undefined : JSON.stringify(body),
  })
  if (!response.ok) {
    throw await toApiError(response)
  }
  if (response.status === 204) {
    return undefined as T
  }
  return (await response.json()) as T
}

async function toApiError(response: Response): Promise<ApiError> {
  let problem: ProblemDetail = {}
  try {
    problem = (await response.json()) as ProblemDetail
  } catch {
    // Not a problem+json body (e.g. a proxy error page).
  }
  const message = problem.detail ?? problem.title ?? `Request failed with status ${response.status}`
  return new ApiError(response.status, message, problem.errors ?? [])
}

/** A human-readable description of any error thrown by the API layer. */
export function describeError(error: unknown): string {
  if (error instanceof ApiError) {
    if (error.fieldErrors.length > 0) {
      return error.fieldErrors.map((e) => `${e.field}: ${e.message}`).join('; ')
    }
    return error.message
  }
  return error instanceof Error ? error.message : String(error)
}
