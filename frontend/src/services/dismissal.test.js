import test from 'node:test'
import assert from 'node:assert/strict'
import { dismissalLabel } from './dismissal.js'

test('names recorded bowler and catcher without inventing missing names', () => {
  assert.equal(dismissalLabel({ kind: 'BOWLED', bowler: 'Player 4' }), 'Bowled by Player 4')
  assert.equal(dismissalLabel({ kind: 'CAUGHT', bowler: 'Player 4', fielder: 'Player 8' }), 'Caught by Player 8 · bowled by Player 4')
  assert.equal(dismissalLabel({ kind: 'STUMPED', bowler: 'Player 4' }), 'Stumped · bowled by Player 4')
  assert.equal(dismissalLabel(null), 'Dismissal details unavailable')
})
