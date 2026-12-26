import { groupOvers } from '../services/overFeed'
import { displayCommentary } from '../services/commentaryDisplay'

/** Shows the backend's current score and format without recalculating cricket state. */
export function MatchHero({ match, latestBall, streamStatus, onSimulate, simulating, admin }) {
  if (!match) return <section className="hero-card"><p>No match is available yet.</p></section>
  const score = latestBall?.cycle === match.cycle && latestBall?.innings === match.innings ? latestBall.score : match.score
  const batting = match.innings === 1 ? match.teams?.[0] : match.teams?.[1]
  const bowling = match.innings === 1 ? match.teams?.[1] : match.teams?.[0]
  return <section className="hero-card" aria-label="Current match score">
    <div className="hero-top"><span className="live-badge"><span className="pulse" /> {match.status === 'LIVE' ? 'LIVE NOW' : match.status}</span><span>{match.format} · MATCH {match.cycle}</span></div>
    <div className="hero-main"><div><span className="eyebrow">{batting} BATTING · INNINGS {match.innings}</span><h1>{batting} <span className="muted">vs</span> {bowling}</h1><p className="hero-subtitle">A new ball arrives every few seconds. Follow every moment.</p></div><div className="score-box"><span className="eyebrow">CURRENT SCORE</span><div className="score-number">{score?.runs ?? '–'}<span>/</span>{score?.wickets ?? '–'}</div><span className="overs">{score?.overs ?? '0.0'} overs · CRR {score?.runRate ?? '0.00'}</span></div></div>
    <div className="hero-bottom"><span>● {streamStatus === 'live' ? 'Ball feed connected' : streamStatus === 'reconnecting' ? 'Reconnecting to live feed' : 'Connecting to live feed'}</span><span>Scores are supplied by the match engine</span>{admin && <button type="button" className="outline-button" onClick={onSimulate} disabled={simulating}>{simulating ? 'Advancing…' : 'Simulate one ball'}</button>}</div>
  </section>
}

/** Describes one committed delivery using only fields supplied by the backend. */
function ballLabel(ball) {
  if (ball.wicket) return `Wicket${ball.wicketKind ? ` · ${ball.wicketKind.toLowerCase().replaceAll('_', ' ')}` : ''}`
  if (ball.extras?.wide) return `${ball.totalRuns} run${ball.totalRuns === 1 ? '' : 's'} · wide`
  if (ball.extras?.noBall) return `${ball.totalRuns} run${ball.totalRuns === 1 ? '' : 's'} · no-ball`
  return `${ball.totalRuns} run${ball.totalRuns === 1 ? '' : 's'}`
}

/** Combines committed balls with optional later AI commentary. */
export function BallFeed({ balls, commentary }) {
  const byBall = new Map(commentary.items.map((item) => [item.seq, item]))
  const overs = groupOvers(balls.items)
  return <section className="panel" aria-labelledby="feed-title">
    <div className="panel-heading"><div><span className="eyebrow">BALL BY BALL</span><h2 id="feed-title">Live feed</h2></div><span className="status-tag" role="status">{balls.status === 'live' ? '● Live' : balls.status === 'loading' ? 'Loading' : '↻ Reconnecting'}</span></div>
    {balls.error && <p className="inline-warning" role="status">{balls.error}</p>}
    {commentary.error && <p className="inline-warning" role="status">{commentary.error}</p>}
    {balls.items.length === 0 ? <p className="empty-state">{balls.status === 'loading' ? 'Loading deliveries…' : 'Waiting for the first delivery.'}</p> : <div className="over-feed">
      {overs.map((over) => <section className="over-group" key={over.key} aria-label={`Match ${over.cycle}, innings ${over.innings}, over ${over.over + 1}`}>
        <div className="over-summary"><div><span className="eyebrow">MATCH {over.cycle} · INNINGS {over.innings}</span><h3>{over.complete ? 'End of' : 'In'} over {over.over + 1}</h3><p>{over.runs} runs · {over.wickets} wicket{over.wickets === 1 ? '' : 's'}{!over.complete ? ' in shown deliveries' : ''}</p></div><strong>{over.score?.runs ?? '–'}/{over.score?.wickets ?? '–'}<small>{over.score?.overs ?? '0.0'} overs · CRR {over.score?.runRate ?? '0.00'}</small></strong></div>
        <ol className="ball-list">{over.balls.map((ball) => <li key={ball.seq} className="ball-row"><span className={ball.wicket ? 'ball-marker wicket' : ball.batterRuns >= 4 ? 'ball-marker boundary' : 'ball-marker'}>{ball.wicket ? 'W' : ball.batterRuns >= 4 ? ball.batterRuns : ball.totalRuns}</span><div className="ball-content"><div className="ball-topline"><strong>{ballLabel(ball)}</strong><span>{ball.over}.{ball.ball} · #{ball.seq}</span></div><p>{displayCommentary(ball, byBall.get(ball.seq)) || `Innings ${ball.innings} · ${ball.score.runs}/${ball.score.wickets} after ${ball.score.overs} overs`}</p>{byBall.get(ball.seq) && <small>{byBall.get(ball.seq).source === 'TEMPLATE' ? 'Match commentary' : 'AI commentary'}</small>}</div></li>)}</ol>
      </section>)}
    </div>}
    <div className="panel-foot">{commentary.status === 'reconnecting' ? 'Commentary is reconnecting. Ball updates continue.' : 'Commentary may appear shortly after each ball.'}</div>
  </section>
}

