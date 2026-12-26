/** Selects newly committed wickets after the last sequence shown to this page. */
export function newWickets(items, lastSeq) {
  return items.filter((ball) => Number.isSafeInteger(ball.seq) && ball.seq > lastSeq && ball.wicket)
}

/** Skips initial history, then advances past each newly received ball once. */
export function advanceWicketCursor(cursor, matchId, status, items) {
  const current = cursor.matchId === matchId ? cursor : { matchId, ready: false, seq: 0 }
  if (!matchId || status === 'loading') return { cursor: current, wickets: [] }
  const newest = items.reduce((seq, ball) => Math.max(seq, Number.isSafeInteger(ball.seq) ? ball.seq : 0), current.seq)
  if (!current.ready) return { cursor: { matchId, ready: true, seq: newest }, wickets: [] }
  return { cursor: { matchId, ready: true, seq: newest }, wickets: newWickets(items, current.seq) }
}

/** Describes a wicket using only the backend's committed delivery fields. */
export function wicketAlert(ball) {
  const score = ball.score ? `${ball.score.runs}/${ball.score.wickets}` : 'Score updating'
  const kind = ball.wicketKind ? ` · ${ball.wicketKind.toLowerCase().replaceAll('_', ' ')}` : ''
  return { title: `Wicket! ${score}`, body: `Match ${ball.cycle} · Innings ${ball.innings}${kind}` }
}
