/** Suggests the next untouched over from the latest authoritative match state. */
export function predictionTarget(match, lastBall) {
  if (!match) return { innings: 1, over: 0 }
  const maxOvers = match.format === 'ODI' ? 50 : 20
  const next = lastBall && lastBall.cycle === match.cycle && lastBall.innings === match.innings
    ? lastBall.over + 1
    : Math.ceil((match.score?.legalBalls || 0) / 6)
  return {
    innings: next >= maxOvers && match.innings === 1 ? 2 : match.innings,
    over: next >= maxOvers ? 0 : next,
  }
}
