import { useEffect, useRef, useState } from 'react'
import { advanceWicketCursor, wicketAlert } from '../services/wicketAlerts'

const STORAGE_KEY = 'krickbuzz.wicket-alerts-enabled'

/** Remembers whether this browser wants wicket alerts. */
function savedPreference() {
  try { return window.localStorage.getItem(STORAGE_KEY) !== 'false' } catch { return true }
}

/** Watches committed ball updates without alerting for initial history. */
export function useWicketAlerts(matchId, balls, onWicket) {
  const [enabled, setEnabled] = useState(savedPreference)
  const [alert, setAlert] = useState(null)
  const cursor = useRef({ matchId: null, ready: false, seq: 0 })

  /** Alerts once per new sequence, including deliveries received after a reconnect. */
  useEffect(() => {
    const next = advanceWicketCursor(cursor.current, matchId, balls.status, balls.items)
    cursor.current = next.cursor
    const { wickets } = next
    for (const ball of wickets) {
      onWicket(ball)
      if (!enabled) continue
      const message = wicketAlert(ball)
      setAlert({ ...message, seq: ball.seq })
    }
  }, [matchId, balls.items, balls.status, enabled, onWicket])

  /** Removes the in-app alert after the fan has had time to read it. */
  useEffect(() => {
    if (!alert) return undefined
    const timer = window.setTimeout(() => setAlert(null), 7000)
    return () => window.clearTimeout(timer)
  }, [alert])

  /** Toggles in-app alerts for this browser. */
  const toggle = () => {
    setEnabled((current) => {
      const next = !current
      try { window.localStorage.setItem(STORAGE_KEY, String(next)) } catch { /* The current page still respects the toggle. */ }
      if (!next) setAlert(null)
      return next
    })
  }

  return { enabled, alert, toggle, dismiss: () => setAlert(null) }
}
