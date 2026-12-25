/** Replaces older raw-field template lines in the feed without changing stored history. */
export function displayCommentary(ball, item) {
  if (!item) return null
  if (!/^Delivery \d+: innings \d+, over /i.test(item.text)) return item.text
  if (ball.wicket) return 'The bowling side has its breakthrough! The batter is out and the fielders celebrate.'
  if (ball.extras?.wide) return 'It drifts beyond the batter and the umpire calls wide.'
  if (ball.extras?.noBall) return 'The bowler oversteps; no-ball called and the batters get another chance.'
  if (ball.batterRuns === 6) return 'The batter gets under it and sends it sailing over the rope. Six!'
  if (ball.batterRuns === 4) return 'The batter finds a gap and the ball races away to the boundary. Four!'
  if (ball.totalRuns === 0) return 'A tidy delivery keeps the batter quiet. No run.'
  return `The batter works it into space and they collect ${ball.totalRuns} run${ball.totalRuns === 1 ? '' : 's'}.`
}
