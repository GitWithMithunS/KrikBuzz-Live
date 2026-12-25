import { useEffect, useState } from 'react'
import { AuthPanel } from './components/AuthPanel'
import { AskPanel, LeaderboardPanel, PredictionPanel } from './components/ActionPanels'
import { ChatPanel, HistoryPanel } from './components/CommunityPanels'
import { BallFeed, MatchHero } from './components/LivePanel'
import { LiveScorecard } from './components/LiveScorecard'
import { useLiveScorecard } from './hooks/useLiveScorecard'
import { useMatchOverview } from './hooks/useMatchOverview'
import { useReplayStream } from './hooks/useReplayStream'
import { matchPath, request } from './services/api'
import { readSession, writeSession } from './services/session'
import './App.css'

const TABS = [
  ['live', 'Live match'],
  ['predict', 'Predictions'],
  ['community', 'Fan zone'],
  ['history', 'History'],
]

/** Holds the live match, fan actions and preserved match history. */
function App() {
  const [tab, setTab] = useState('live')
  const [session, setSession] = useState(readSession)
  const [cycles, setCycles] = useState([])
  const [cyclesLoading, setCyclesLoading] = useState(true)
  const [cyclesError, setCyclesError] = useState('')
  const [simulating, setSimulating] = useState(false)
  const [simulateError, setSimulateError] = useState('')
  const [verificationNotice, setVerificationNotice] = useState('')
  const { match, loading, error } = useMatchOverview()
  const matchId = match?.id

  const balls = useReplayStream({ matchId, socketPath: '/ws', cursorKey: 'seq', restPath: matchId ? matchPath(matchId, '/balls') : '', restField: 'balls', limit: 70 })
  const commentary = useReplayStream({ matchId, socketPath: '/ws/commentary', cursorKey: 'eventSeq', restPath: matchId ? matchPath(matchId, '/commentary') : '', restField: 'commentary', limit: 100 })
  const chat = useReplayStream({ matchId, socketPath: '/ws/chat', cursorKey: 'message.seq', limit: 80 })
  const lastBall = balls.items.at(-1)
  const liveScorecard = useLiveScorecard(matchId, match?.cycle, lastBall?.seq)

  /** Refreshes the preserved match list for history and question selection. */
  useEffect(() => {
    if (!matchId) return undefined
    let active = true
    const refresh = async () => {
      try {
        const data = await request(matchPath(matchId, '/cycles'))
        if (active) { setCycles(data.cycles || []); setCyclesLoading(false); setCyclesError('') }
      } catch (failure) {
        if (active) { setCyclesLoading(false); setCyclesError(failure.message) }
      }
    }
    refresh()
    const timer = window.setInterval(refresh, 20000)
    return () => { active = false; window.clearInterval(timer) }
  }, [matchId])

  /** Keeps the current tab's login in session storage. */
  const changeSession = (next) => {
    writeSession(next)
    setSession(next)
  }

  /** Exchanges the single-use email-link token for a FAN session. */
  useEffect(() => {
    const token = new URLSearchParams(window.location.hash.replace(/^#/, '')).get('verify')
    if (!token) return
    window.history.replaceState(null, '', window.location.pathname + window.location.search)
    request('/api/auth/verify-email', { method: 'POST', body: { token } })
      .then((next) => { writeSession(next); setSession(next); setVerificationNotice('Email verified. Your fan account is ready.') })
      .catch((failure) => setVerificationNotice(failure.message))
  }, [])

  /** Advances one ball through the documented ADMIN endpoint. */
  const simulate = async () => {
    setSimulating(true)
    setSimulateError('')
    try {
      await request(matchPath(matchId, '/simulate'), { method: 'POST', token: session.token })
    } catch (failure) {
      setSimulateError(failure.message)
    } finally {
      setSimulating(false)
    }
  }

  return <div className="app-shell">
    <header className="site-header"><div className="header-inner"><a href="#main" className="brand" aria-label="Krickbuzz Live home"><span className="brand-mark">K<span>●</span></span><span>KRICKBUZZ <em>LIVE</em></span></a><span className="header-note">THE MATCH NEVER STOPS</span><div className="header-right"><span className="header-live"><span className="pulse" /> LIVE CRICKET</span>{session && <span className="header-user">Hi, {session.user.name}</span>}</div></div></header>
    <main id="main" className="container"><div className="page-intro"><div><span className="eyebrow">YOUR FRONT ROW SEAT</span><h1>Inside the <em>game.</em></h1><p>Live scores, every delivery, and a community that feels every moment.</p></div><div className="intro-decoration" aria-hidden="true">✦</div></div>
      {verificationNotice && <div className="verification-banner" role="status">{verificationNotice}</div>}
      {error && <div className="banner-error" role="alert">Could not refresh match: {error}</div>}
      {loading && !match ? <div className="loading-card" role="status">Loading the match centre…</div> : <>
        <MatchHero match={match} latestBall={lastBall} streamStatus={balls.status} admin={session?.user?.role === 'ADMIN'} onSimulate={simulate} simulating={simulating} />
        {simulateError && <p className="form-error" role="alert">{simulateError}</p>}
        <nav className="tabs" aria-label="Match centre sections">{TABS.map(([id, label]) => <button type="button" key={id} className={tab === id ? 'active' : ''} aria-current={tab === id ? 'page' : undefined} onClick={() => setTab(id)}>{label}</button>)}</nav>
        {tab === 'live' && <div className="content-grid"><div className="live-main"><LiveScorecard match={match} scorecard={liveScorecard} /><BallFeed balls={balls} commentary={commentary} /></div><aside className="sidebar">{!session && <AuthPanel session={session} onSession={changeSession} />}<LeaderboardPanel matchId={matchId} /><AskPanel matchId={matchId} token={session?.token} cycles={cycles} /></aside></div>}
        {tab === 'predict' && <div className="content-grid"><PredictionPanel key={`${match?.cycle}-${match?.innings}`} match={match} lastBall={lastBall} token={session?.token} /><aside className="sidebar"><LeaderboardPanel matchId={matchId} />{!session && <AuthPanel session={session} onSession={changeSession} />}</aside></div>}
        {tab === 'community' && <div className="content-grid"><ChatPanel matchId={matchId} stream={chat} token={session?.token} /><aside className="sidebar">{!session && <AuthPanel session={session} onSession={changeSession} />}<AskPanel matchId={matchId} token={session?.token} cycles={cycles} /></aside></div>}
        {tab === 'history' && <HistoryPanel matchId={matchId} cycles={cycles} loading={cyclesLoading} error={cyclesError} />}
        {session && <div className="signed-in-row"><AuthPanel session={session} onSession={changeSession} /></div>}
      </>}
    </main>
    <footer className="site-footer"><span>KRICKBUZZ LIVE</span><span>Built for every ball.</span></footer>
  </div>
}

export default App
