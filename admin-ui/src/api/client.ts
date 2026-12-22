export class ApiError extends Error {
  readonly status: number

  constructor(status: number, message: string) {
    super(message)
    this.name = 'ApiError'
    this.status = status
  }
}

// The backend rejects admin requests without this header (CSRF protection, ADR-0006).
const DEFAULT_HEADERS = {
  Accept: 'application/json',
  'X-Requested-With': 'XMLHttpRequest',
}

export async function apiGet<T>(path: string): Promise<T> {
  const response = await fetch(path, { headers: DEFAULT_HEADERS })
  if (!response.ok) {
    throw new ApiError(response.status, `GET ${path} failed with ${response.status}`)
  }
  return (await response.json()) as T
}

export interface PingResponse {
  status: string
}

export function fetchPing(): Promise<PingResponse> {
  return apiGet<PingResponse>('/api/admin/ping')
}
