import { useEffect, useRef, useState } from 'react'
import { matchPath, request } from '../services/api'
import { dismissalLabel } from '../services/dismissal'

/** Shows accepted chat messages and posts new messages through moderation. */
export function ChatPanel({ matchId, stream, token }) {
  const [text, setText] = useState('')
  const [notice, setNotice] = useState('')
  const [busy, setBusy] = useState(false)
  const messages = useRef(null)
  const followLatest = useRef(true)
  const latestMessage = stream.items.at(-1)?.message?.seq

  /** Follows new messages only while the fan is near the bottom of chat. */
  useEffect(() => {
    if (followLatest.current && messages.current) messages.current.scrollTop = messages.current.scrollHeight
  }, [latestMessage])

  /** Remembers when the fan scrolls up to read older messages. */
  const rememberScroll = (event) => {
    const pane = event.currentTarget
    followLatest.current = pane.scrollHeight - pane.scrollTop - pane.clientHeight < 48
  }

  /** Sends text to the moderated REST endpoint before it can appear in the stream. */
  const submit = async (event) => {
    event.preventDefault()
    setBusy(true)
    setNotice('')
    try {
      await request(matchPath(matchId, '/chat'), { method: 'POST', token, body: { text } })
      setText('')
    } catch (error) {
      setNotice(error.status === 503 ? 'Moderation is temporarily unavailable. Please try again later.' : error.message)
    } finally {
      setBusy(false)
    }
  }
  return <section className="panel chat-panel" aria-labelledby="chat-title"><div className="panel-heading"><div><span className="eyebrow">MATCH ROOM</span><h2 id="chat-title">Fan chat</h2></div><span className="status-tag" role="status">{stream.status === 'live' ? '● Connected' : stream.status === 'loading' ? 'Loading' : '↻ Reconnecting'}</span></div>
    {stream.error && <p className="inline-warning" role="status">{stream.error}</p>}
    <div className="chat-messages" ref={messages} onScroll={rememberScroll} role="log" aria-live="polite" aria-label="Accepted fan messages">{stream.items.length ? stream.items.map((event) => <div className="chat-message" key={event.message.seq}><span className="avatar small">{event.message.user.name?.slice(0, 1).toUpperCase()}</span><div><div className="chat-meta"><strong>{event.message.user.name}</strong><time>{new Date(event.message.createdAt).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}</time></div><p>{event.message.text}</p></div></div>) : <p className="empty-state">{stream.status === 'loading' ? 'Loading chat…' : 'No messages yet. Be the first to say hello.'}</p>}</div>
    <form className="chat-form" onSubmit={submit}><label className="sr-only" htmlFor="chat-text">Your message</label><input id="chat-text" value={text} onChange={(event) => setText(event.target.value)} maxLength={500} required placeholder={token ? 'Share a thought about the match…' : 'Log in to join the chat'} disabled={!token} /><button className="primary-button" disabled={!token || busy || !text.trim()}>{busy ? 'Sending…' : 'Send'}</button></form>
    {notice && <p className="form-error" role="alert">{notice}</p>}
    <div className="panel-foot">Messages are moderated before they appear.</div>
  </section>
}

/** Lists preserved cycles and loads their authoritative player summaries. */
export function HistoryPanel({ matchId, cycles, loading, error }) {
  const [selected, setSelected] = useState(null)
  const [summary, setSummary] = useState(null)
  const [summaryError, setSummaryError] = useState('')
  const [busy, setBusy] = useState(false)
  const completed = cycles.filter((cycle) => cycle.status === 'COMPLETE')

  /** Loads the selected finished match without deriving player totals in the UI. */
  useEffect(() => {
    if (!matchId || !selected) return undefined
    let active = true
    request(matchPath(matchId, `/cycles/${selected}/summary`)).then((data) => {
      if (active) { setSummary(data); setSummaryError(''); setBusy(false) }
    }).catch((failure) => {
      if (active) { setSummary(null); setSummaryError(failure.message); setBusy(false) }
    })
    return () => { active = false }
  }, [matchId, selected])

  /** Chooses one completed cycle for the summary panel. */
  const choose = (cycle) => {
    setSelected(cycle)
    setSummary(null)
    setSummaryError('')
    setBusy(true)
  }

  return <div className="history-grid"><section className="panel" aria-labelledby="history-title"><div className="panel-heading"><div><span className="eyebrow">THE ARCHIVE</span><h2 id="history-title">Past matches</h2></div></div>
    {error && <p className="form-error" role="alert">{error}</p>}
    {completed.length ? <ul className="cycle-list">{completed.map((cycle) => <li key={cycle.cycle}><button type="button" className={selected === cycle.cycle ? 'cycle-card active' : 'cycle-card'} onClick={() => choose(cycle.cycle)}><span><strong>Match {cycle.cycle}</strong><small>{cycle.format} · {cycle.completedAt ? new Date(cycle.completedAt).toLocaleDateString() : 'Completed'}</small></span><span className="cycle-result">{cycle.result || 'View result'} →</span></button></li>)}</ul> : <p className="empty-state">{loading ? 'Loading match history…' : 'No completed matches yet.'}</p>}
  </section><section className="panel summary-panel" aria-labelledby="summary-title"><div className="panel-heading"><div><span className="eyebrow">MATCH RECORD</span><h2 id="summary-title">Player summary</h2></div></div>
    {!selected && <p className="empty-state">Choose a completed match to see its result and player statistics.</p>}
    {busy && <p className="empty-state">Loading player totals…</p>}
    {summaryError && <p className="form-error" role="alert">{summaryError}</p>}
    {summary && <>
      <div className="summary-result"><span className="eyebrow">{summary.format} · MATCH {summary.cycle}</span><strong>{summary.result}</strong></div>
      <div className="innings-summary">{summary.innings?.map((innings) => <div key={innings.number}><span>{innings.battingTeam}</span><strong>{innings.runs}/{innings.wickets}</strong><small>{innings.overs} overs · CRR {innings.runRate}</small></div>)}</div>
      <div className="summary-table-heading">Batting</div>
      <div className="table-scroll summary-table"><table><thead><tr><th scope="col">Batter</th><th scope="col">Team</th><th scope="col">R</th><th scope="col">B</th><th scope="col">4s</th><th scope="col">6s</th><th scope="col">S/R</th><th scope="col" title="Runs per dismissal">Avg</th></tr></thead><tbody>{summary.players?.map((player) => <tr key={player.id}><th scope="row">{player.name}<small>{player.dismissed ? dismissalLabel(player.dismissal) : player.ballsFaced || player.runs ? 'Not out' : 'Yet to bat'}</small></th><td>{player.team}</td><td>{player.runs}</td><td>{player.ballsFaced}</td><td>{player.fours}</td><td>{player.sixes}</td><td>{player.strikeRate}</td><td>{player.battingAverage}</td></tr>)}</tbody></table></div>
      <div className="summary-table-heading">Bowling</div>
      <div className="table-scroll summary-table"><table><thead><tr><th scope="col">Bowler</th><th scope="col">Team</th><th scope="col">O</th><th scope="col">R</th><th scope="col">W</th><th scope="col">Econ</th><th scope="col" title="Runs conceded per wicket">Avg</th></tr></thead><tbody>{summary.players?.filter((player) => player.bowlingLegalBalls || player.wides || player.noBalls || player.wickets).map((player) => <tr key={player.id}><th scope="row">{player.name}</th><td>{player.team}</td><td>{player.bowlingOvers}</td><td>{player.runsConceded}</td><td>{player.wickets}</td><td>{player.economy}</td><td>{player.bowlingAverage}</td></tr>)}</tbody></table></div>
      <div className="summary-table-heading">Fielding</div>
      <div className="table-scroll summary-table"><table><thead><tr><th scope="col">Player</th><th scope="col">Team</th><th scope="col">Catches</th><th scope="col">Run outs</th></tr></thead><tbody>{summary.players?.filter((player) => player.catches || player.runOuts).map((player) => <tr key={player.id}><th scope="row">{player.name}</th><td>{player.team}</td><td>{player.catches}</td><td>{player.runOuts}</td></tr>)}</tbody></table></div>
    </>}
  </section></div>
}
