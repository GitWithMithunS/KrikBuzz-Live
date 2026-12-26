/** Describes a stored dismissal without guessing missing participants. */
export function dismissalLabel(dismissal) {
  if (!dismissal?.kind) return 'Dismissal details unavailable'
  const bowler = dismissal.bowler ? ` by ${dismissal.bowler}` : ''
  const fielder = dismissal.fielder ? ` by ${dismissal.fielder}` : ''
  switch (dismissal.kind) {
    case 'BOWLED': return `Bowled${bowler}`
    case 'CAUGHT': return `Caught${fielder}${dismissal.bowler ? ` · bowled by ${dismissal.bowler}` : ''}`
    case 'STUMPED': return `Stumped${fielder}${dismissal.bowler ? ` · bowled by ${dismissal.bowler}` : ''}`
    case 'LBW': return `LBW${bowler ? ` · bowled${bowler}` : ''}`
    case 'RUN_OUT': return `Run out${fielder}`
    case 'HIT_WICKET': return `Hit wicket${bowler ? ` · bowled${bowler}` : ''}`
    default: return dismissal.kind.toLowerCase().replaceAll('_', ' ')
  }
}
