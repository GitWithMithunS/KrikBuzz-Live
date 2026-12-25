import { useEffect, useState } from 'react'
import { request, socketEndpoint } from '../services/api'
import { appendEvent, eventCursor, latestCursor } from './sequence'

/** Replays persisted events and reconnects from the last accepted sequence. */
export function useReplayStream({ matchId, socketPath, cursorKey, restPath, restField, limit = 60 }) {
  const [state, setState] = useState({ items: [], status: 'loading', error: '' })

  useEffect(() => {
    if (!matchId) return undefined
    let closed = false
    let socket
    let timer
    let cursor = 0
    let failures = 0
    const abort = new AbortController()

    /** Accepts one event only after its sequence advances. */
    const receive = (event) => {
      const next = eventCursor(event, cursorKey)
      if (!Number.isSafeInteger(next) || next <= cursor) return
      cursor = next
      setState((previous) => ({ ...previous, items: appendEvent(previous.items, event, cursorKey, limit) }))
    }

    /** Opens the public read-only stream at the last applied cursor. */
    const connect = () => {
      if (closed) return
      setState((previous) => ({ ...previous, status: failures ? 'reconnecting' : 'connecting' }))
      socket = new WebSocket(socketEndpoint(socketPath, { matchId, since: cursor }))
      socket.onopen = () => {
        failures = 0
        setState((previous) => ({ ...previous, status: 'live', error: '' }))
      }
      socket.onmessage = (message) => {
        try { receive(JSON.parse(message.data)) } catch { /* Ignore an invalid frame. */ }
      }
      socket.onclose = () => {
        if (closed) return
        failures += 1
        setState((previous) => ({ ...previous, status: 'reconnecting' }))
        const delay = Math.min(30000, 500 * (2 ** Math.min(failures - 1, 6)))
        timer = window.setTimeout(connect, Math.round(delay * (0.8 + Math.random() * 0.4)))
      }
      socket.onerror = () => socket.close()
    }

    /** Loads an initial history snapshot before the socket replays the handoff. */
    const start = async () => {
      setState({ items: [], status: 'loading', error: '' })
      if (restPath) {
        try {
          const data = await request(`${restPath}?since=0`, { signal: abort.signal })
          if (closed) return
          const history = Array.isArray(data?.[restField]) ? data[restField] : []
          cursor = latestCursor(history, cursorKey)
          setState({ items: history.slice(-limit), status: 'connecting', error: '' })
        } catch (error) {
          if (closed) return
          setState({ items: [], status: 'connecting', error: `History unavailable: ${error.message}` })
        }
      }
      connect()
    }
    start()
    return () => {
      closed = true
      abort.abort()
      window.clearTimeout(timer)
      socket?.close()
    }
  }, [matchId, socketPath, cursorKey, restPath, restField, limit])

  return state
}
