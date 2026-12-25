const KEY = 'krickbuzz-session'

/** Restores the current tab's login without sharing it with other tabs. */
export function readSession() {
  try {
    const saved = JSON.parse(sessionStorage.getItem(KEY) || 'null')
    return saved?.token && saved?.user ? saved : null
  } catch {
    return null
  }
}

/** Stores or clears a login for the current tab. */
export function writeSession(session) {
  if (session) sessionStorage.setItem(KEY, JSON.stringify(session))
  else sessionStorage.removeItem(KEY)
}
