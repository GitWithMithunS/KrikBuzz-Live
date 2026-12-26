import { useEffect, useRef, useState } from 'react'
import { matchPath, request } from '../services/api'
import { predictionTarget } from '../services/predictionTarget'

const BUCKETS = ['0-5', '6-10', '11+']

/** Lets a signed-in fan submit a future over prediction. */
export function PredictionPanel({ match, lastBall, token }) {
  const [inningsChoice, setInningsChoice] = useState(null)
  const [overChoice, setOverChoice] = useState(null)
  const [bucket, setBucket] = useState('6-10')
  const [notice, setNotice] = useState('')
  const [busy, setBusy] = useState(false)
  const maxOvers = match?.format === 'ODI' ? 50 : 20
  const target = predictionTarget(match, lastBall)
  const innings = inningsChoice ?? target.innings
  const over = overChoice ?? target.over

  /** Sends the chosen zero-based over and bucket to the authoritative server. */
  const submit = async (event) => {
    event.preventDefault()
    setNotice('')
    setBusy(true)
    try {
      const data = await request(matchPath(match.id, '/predictions'), { method: 'POST', token, body: { innings: Number(innings), over: Number(over), bucket } })
      setNotice(`Prediction saved for innings ${data.prediction.innings}, over ${data.prediction.over + 1}.`)
    } catch (error) {
      setNotice(error.status === 409 ? 'That over has started or your prediction already exists.' : error.message)
    } finally {
      setBusy(false)
    }
  }

  return <section className="panel" aria-labelledby="prediction-title"><div className="panel-heading"><div><span className="eyebrow">MAKE YOUR CALL</span><h2 id="prediction-title">Predict the over</h2></div><span className="panel-icon">↗</span></div><p className="panel-copy">Pick the runs for an over that has not started. Exact picks earn 10 points; adjacent picks earn 3.</p>
    <form className="form-stack" onSubmit={submit}>
      <div className="field-row"><label>Innings<select value={innings} onChange={(event) => setInningsChoice(Number(event.target.value))}><option value={1}>1st innings</option><option value={2}>2nd innings</option></select></label><label>Over number<input type="number" min="1" max={maxOvers} value={Number(over) + 1} onChange={(event) => setOverChoice(Number(event.target.value) - 1)} required /></label></div>
      <fieldset className="bucket-field"><legend>Runs in this over</legend><div className="bucket-options">{BUCKETS.map((value) => <label key={value} className={bucket === value ? 'bucket selected' : 'bucket'}><input type="radio" name="bucket" value={value} checked={bucket === value} onChange={() => setBucket(value)} /><span>{value}</span></label>)}</div></fieldset>
      {notice && <p className="form-note" role="status">{notice}</p>}
      <button className="primary-button" disabled={!token || busy || !match}>{!token ? 'Log in to predict' : busy ? 'Saving…' : 'Submit prediction'}</button>
    </form>
  </section>
}

/** Refreshes the server-ranked leaderboard while the match is open. */
export function LeaderboardPanel({ matchId }) {
  const [state, setState] = useState({ entries: [], loading: true, error: '' })
  useEffect(() => {
    if (!matchId) return undefined
    let active = true
    /** Reads ranked points instead of calculating them in the UI. */
    const refresh = async () => {
      try {
        const data = await request(matchPath(matchId, '/leaderboard'))
        if (active) setState({ entries: data.entries || [], loading: false, error: '' })
      } catch (error) {
        if (active) setState((previous) => ({ ...previous, loading: false, error: error.message }))
      }
    }
    refresh()
    const timer = window.setInterval(refresh, 15000)
    return () => { active = false; window.clearInterval(timer) }
  }, [matchId])
  return <section className="panel" aria-labelledby="leaderboard-title"><div className="panel-heading"><div><span className="eyebrow">THE STANDINGS</span><h2 id="leaderboard-title">Leaderboard</h2></div><span className="panel-icon">★</span></div>
    {state.error && <p className="form-error" role="alert">{state.error}</p>}
    {state.entries.length ? <ol className="leader-list">{state.entries.slice(0, 10).map((entry) => <li key={entry.userId}><span className="rank">{String(entry.rank).padStart(2, '0')}</span><span>{entry.name}</span><strong>{entry.points} pts</strong></li>)}</ol> : <p className="empty-state">{state.loading ? 'Loading standings…' : 'No predictions scored yet.'}</p>}
  </section>
}

/** Asks a match-scoped question grounded by the backend's stored statistics. */
export function AskPanel({ matchId, token, cycles, focusRequest = 0, onMascotMood = () => {} }) {
  const [question, setQuestion] = useState('')
  const [cycle, setCycle] = useState('')
  const [answer, setAnswer] = useState('')
  const [busy, setBusy] = useState(false)
  const questionRef = useRef(null)
  /** Focuses the question when the floating companion is activated. */
  useEffect(() => {
    if (!focusRequest) return
    questionRef.current?.focus({ preventScroll: true })
    questionRef.current?.scrollIntoView({ behavior: 'smooth', block: 'center' })
  }, [focusRequest])

  /** Sends only a question and optional selected cycle to the backend. */
  const submit = async (event) => {
    event.preventDefault()
    setBusy(true)
    onMascotMood('thinking')
    setAnswer('')
    try {
      const data = await request(matchPath(matchId, '/ask'), { method: 'POST', token, body: { question, ...(cycle ? { cycle: Number(cycle) } : {}) } })
      setAnswer(data.answer)
      onMascotMood('ready')
    } catch (error) {
      setAnswer(error.message)
      onMascotMood('error')
    } finally {
      setBusy(false)
    }
  }
  return <section className="panel ask-panel" aria-labelledby="ask-title"><div className="panel-heading"><div><span className="eyebrow">MATCH INTELLIGENCE</span><h2 id="ask-title">Ask the Match</h2></div><span className="panel-icon">✦</span></div><p className="panel-copy">Ask for the live score, match analysis, player figures, or a tentative prediction. Answers use the latest stored match snapshot when you ask.</p>
    <form className="form-stack" onSubmit={submit}><label>Match cycle<select value={cycle} onChange={(event) => setCycle(event.target.value)}><option value="">Current match</option>{cycles.map((item) => <option value={item.cycle} key={item.cycle}>Match {item.cycle} · {item.format}</option>)}</select></label><label>Your question<textarea ref={questionRef} value={question} onFocus={() => { if (!busy) onMascotMood('curious') }} onBlur={() => { if (!busy) onMascotMood('idle') }} onChange={(event) => setQuestion(event.target.value)} maxLength={200} required rows={3} placeholder="Who looks better placed to win?" /></label><button className="primary-button" disabled={!token || busy || !matchId}>{!token ? 'Log in to ask' : busy ? 'Checking match data…' : 'Ask question'}</button></form>
    {answer && <div className="answer-box" role="status"><span className="eyebrow">ANSWER</span><p>{answer}</p></div>}
  </section>
}
