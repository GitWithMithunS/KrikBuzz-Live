import { useEffect, useState } from 'react'
import { request } from '../services/api'

/** Refreshes the authoritative current match card while the page is open. */
export function useMatchOverview() {
  const [state, setState] = useState({ match: null, loading: true, error: '' })

  useEffect(() => {
    let active = true
    /** Loads the first available match without calculating scores in the client. */
    const refresh = async () => {
      try {
        const data = await request('/api/matches')
        if (active) setState({ match: data.matches?.find((item) => item.id === 'demo') || data.matches?.[0] || null, loading: false, error: '' })
      } catch (error) {
        if (active) setState((previous) => ({ ...previous, loading: false, error: error.message }))
      }
    }
    refresh()
    const timer = window.setInterval(refresh, 5000)
    return () => { active = false; window.clearInterval(timer) }
  }, [])

  return state
}
