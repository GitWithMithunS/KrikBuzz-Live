import { useEffect, useState } from 'react'
import { matchPath, request } from '../services/api'

/** Refreshes the stored scorecard when a ball arrives and during socket gaps. */
export function useLiveScorecard(matchId, cycle, ballSeq) {
  const [state, setState] = useState({ card: null, loading: true, error: '' })

  useEffect(() => {
    if (!matchId || !cycle) return undefined
    let active = true
    let controller = null
    /** Reads one consistent snapshot for the selected match cycle. */
    const refresh = async () => {
      controller?.abort()
      controller = new AbortController()
      try {
        const card = await request(matchPath(matchId, `/cycles/${cycle}/scorecard`), { signal: controller.signal })
        if (active) setState({ card, loading: false, error: '' })
      } catch (failure) {
        if (active && failure.name !== 'AbortError') setState((previous) => ({ ...previous, loading: false, error: failure.message }))
      }
    }
    refresh()
    const timer = window.setInterval(refresh, 5000)
    return () => { active = false; window.clearInterval(timer); controller?.abort() }
  }, [matchId, cycle, ballSeq])

  return state
}
