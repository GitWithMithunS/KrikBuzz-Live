import { useState } from 'react'

/** Presents authoritative batting and bowling figures while the match runs. */
export function LiveScorecard({ match, scorecard }) {
  const [choice, setChoice] = useState(null)
  const selected = choice?.cycle === match?.cycle ? choice.innings : match?.innings || 1
  const card = scorecard.card?.cycle === match?.cycle ? scorecard.card : null
  const innings = card?.innings?.find((item) => item.number === selected) || card?.innings?.at(-1)
  const batting = card?.players?.filter((player) => player.team === innings?.battingTeam) || []
  const bowling = card?.players?.filter((player) => player.team !== innings?.battingTeam
    && (player.bowlingLegalBalls || player.wides || player.noBalls || player.wickets)) || []

  return <section className="panel live-scorecard" aria-labelledby="scorecard-title">
    <div className="panel-heading"><div><span className="eyebrow">LIVE MATCH SUMMARY</span><h2 id="scorecard-title">Scorecard</h2></div><span className="status-tag">{card?.format || match?.format || 'Match'} · {card?.status || match?.status || 'Loading'}</span></div>
    {scorecard.error && <p className="inline-warning" role="status">Scorecard is reconnecting: {scorecard.error}</p>}
    {!card ? <p className="empty-state">{scorecard.loading ? 'Loading player figures…' : 'Waiting for the match scorecard.'}</p> : <>
      <div className="scorecard-teams">{card.innings.map((item) => <button type="button" key={item.number} className={innings?.number === item.number ? 'selected' : ''} onClick={() => setChoice({ cycle: match.cycle, innings: item.number })} aria-pressed={innings?.number === item.number}><span>{item.battingTeam}</span><strong>{item.runs}/{item.wickets}</strong><small>{item.overs} overs</small></button>)}</div>
      {innings && <>
        <div className="scorecard-section-title"><strong>Batting · {innings.battingTeam}</strong><span>{innings.runs}/{innings.wickets} ({innings.overs})</span></div>
        <div className="table-scroll scorecard-table"><table><thead><tr><th scope="col">Batter</th><th scope="col">R</th><th scope="col">B</th><th scope="col">4s</th><th scope="col">6s</th><th scope="col">S/R</th></tr></thead><tbody>{batting.map((player) => <tr key={player.id}><th scope="row">{player.name}<small>{player.dismissed ? 'Out' : player.ballsFaced || player.runs ? 'Not out' : 'Yet to bat'}</small></th><td>{player.runs}</td><td>{player.ballsFaced}</td><td>{player.fours}</td><td>{player.sixes}</td><td>{player.strikeRate}</td></tr>)}</tbody></table></div>
        <div className="scorecard-section-title"><strong>Bowling · {card.teams.find((team) => team !== innings.battingTeam)}</strong></div>
        {bowling.length ? <div className="table-scroll scorecard-table"><table><thead><tr><th scope="col">Bowler</th><th scope="col">O</th><th scope="col">R</th><th scope="col">W</th><th scope="col">Econ</th></tr></thead><tbody>{bowling.map((player) => <tr key={player.id}><th scope="row">{player.name}</th><td>{player.bowlingOvers}</td><td>{player.runsConceded}</td><td>{player.wickets}</td><td>{player.economy}</td></tr>)}</tbody></table></div> : <p className="empty-state">No bowling figures yet.</p>}
      </>}
    </>}
    <div className="panel-foot">Player figures come from committed match deliveries and refresh as the game runs.</div>
  </section>
}
