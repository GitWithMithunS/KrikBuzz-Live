/** Identifies the next delivery's participants from the latest committed ball. */
export function activePlayers(match, card, innings, lastBall) {
  const none = { strikerId: null, nonStrikerId: null, bowlerId: null }
  if (!match || !card || !innings || !lastBall || card.status !== 'LIVE'
      || card.cycle !== match.cycle || innings.number !== match.innings
      || lastBall.cycle !== match.cycle || lastBall.innings !== innings.number) return none

  const legalBalls = lastBall.score?.legalBalls
  const maxLegalBalls = match.format === 'ODI' ? 300 : 120
  if (!Number.isInteger(legalBalls) || lastBall.score.wickets >= 10 || legalBalls >= maxLegalBalls
      || innings.number === 2 && innings.target != null && lastBall.score.runs >= innings.target) return none

  let strikerId = lastBall.strikerId
  let nonStrikerId = lastBall.nonStrikerId
  if (lastBall.wicket) {
    // The current demo engine dismisses the striker and sends in the next roster batter.
    const batting = card.players.filter((player) => player.team === innings.battingTeam)
    strikerId = batting[lastBall.score.wickets + 1]?.id ?? null
  }

  const runningRuns = lastBall.batterRuns + (lastBall.extras?.bye || 0) + (lastBall.extras?.legBye || 0)
  if (runningRuns % 2 !== 0) [strikerId, nonStrikerId] = [nonStrikerId, strikerId]
  const overEnded = lastBall.legalDelivery && legalBalls % 6 === 0
  if (overEnded) [strikerId, nonStrikerId] = [nonStrikerId, strikerId]

  return { strikerId, nonStrikerId, bowlerId: overEnded ? null : lastBall.bowlerId }
}
