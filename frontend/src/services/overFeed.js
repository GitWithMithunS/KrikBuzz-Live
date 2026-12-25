/** Groups stored deliveries by cycle, innings and over without crossing match boundaries. */
export function groupOvers(balls) {
  const groups = []
  for (const ball of [...balls].reverse()) {
    const key = `${ball.cycle}:${ball.innings}:${ball.over}`
    let group = groups.at(-1)
    if (!group || group.key !== key) {
      group = { key, cycle: ball.cycle, innings: ball.innings, over: ball.over, balls: [] }
      groups.push(group)
    }
    group.balls.push(ball)
  }
  return groups.map((group) => {
    const chronological = [...group.balls].reverse()
    const legalCount = chronological.filter((ball) => ball.legalDelivery).length
    const complete = legalCount >= 6
    return {
      ...group,
      runs: chronological.reduce((sum, ball) => sum + ball.totalRuns, 0),
      wickets: chronological.filter((ball) => ball.wicket).length,
      score: group.balls[0].score,
      complete,
    }
  })
}
