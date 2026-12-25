const base = (import.meta.env.VITE_API_BASE_URL || '').replace(/\/$/, '')

/** Resolves an API or socket path against the configured backend origin or prefix. */
export function endpoint(path) {
  return new URL(`${base}${path}`, window.location.origin)
}

/** Builds a WebSocket URL through the same development proxy or configured backend. */
export function socketEndpoint(path, params) {
  const url = endpoint(path)
  url.protocol = url.protocol === 'https:' ? 'wss:' : 'ws:'
  Object.entries(params).forEach(([key, value]) => url.searchParams.set(key, String(value)))
  return url.toString()
}

/** Sends JSON and surfaces the backend's safe error message and status. */
export async function request(path, { method = 'GET', token, body, signal } = {}) {
  const response = await fetch(endpoint(path), {
    method,
    signal,
    headers: {
      ...(body ? { 'Content-Type': 'application/json' } : {}),
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
    },
    ...(body ? { body: JSON.stringify(body) } : {}),
  })
  const data = await response.json().catch(() => null)
  if (!response.ok) {
    const error = new Error(data?.error?.message || `Request failed (${response.status})`)
    error.status = response.status
    throw error
  }
  return data
}

/** Returns the match's public API path. */
export function matchPath(id, suffix = '') {
  return `/api/matches/${encodeURIComponent(id)}${suffix}`
}
