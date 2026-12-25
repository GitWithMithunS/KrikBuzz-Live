import assert from 'node:assert/strict'
import test from 'node:test'
import { displayCommentary } from './commentaryDisplay.js'

test('shows outcome-correct text for an older raw template without changing AI lines', () => {
  const ball = { batterRuns: 4, totalRuns: 4, wicket: false, extras: {} }
  assert.match(displayCommentary(ball, { text: 'Delivery 189: innings 2, over 9, ball 5, batter runs 4, total runs 4.' }), /boundary/)
  assert.equal(displayCommentary(ball, { text: 'A lovely drive finds the rope.' }), 'A lovely drive finds the rope.')
})
