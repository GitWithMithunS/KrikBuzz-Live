/** Reads a top-level or nested replay cursor from an event. */
export function eventCursor(event, cursorKey) {
  return Number(cursorKey.split('.').reduce((value, part) => value?.[part], event))
}

/** Keeps a bounded, unique sequence of committed events in arrival order. */
export function appendEvent(current, event, cursorKey, limit = 60) {
  const cursor = eventCursor(event, cursorKey)
  if (!Number.isSafeInteger(cursor) || cursor < 1) return current
  if (current.some((item) => eventCursor(item, cursorKey) === cursor)) return current
  return [...current, event].sort((a, b) => eventCursor(a, cursorKey) - eventCursor(b, cursorKey)).slice(-limit)
}

/** Finds the newest replay cursor in a batch. */
export function latestCursor(events, cursorKey) {
  return events.reduce((last, event) => Math.max(last, eventCursor(event, cursorKey) || 0), 0)
}
