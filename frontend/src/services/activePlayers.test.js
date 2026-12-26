import test from 'node:test'
import assert from 'node:assert/strict'
import { activePlayers } from './activePlayers.js'

const match = { cycle: 3, innings: 1, format: 'T20' }
const card = { cycle: 3, status: 'LIVE', players: [1, 2, 3].map((id) => ({ id, team: 'A' })) }
const innings = { number: 1, battingTeam: 'A' }
const ball = { cycle: 3, innings: 1, strikerId: 1, nonStrikerId: 2, bowlerId: 20,
  batterRuns: 0, extras: {}, wicket: false, legalDelivery: true, score: { runs: 4, wickets: 0, legalBalls: 2 } }

test('keeps both batters and the current bowler after a dot ball', () => {
  assert.deepEqual(activePlayers(match, card, innings, ball), { strikerId: 1, nonStrikerId: 2, bowlerId: 20 })
})

test('switches batting ends after a single or a completed over', () => {
  assert.equal(activePlayers(match, card, innings, { ...ball, batterRuns: 1 }).strikerId, 2)
  assert.deepEqual(activePlayers(match, card, innings, { ...ball, score: { ...ball.score, legalBalls: 6 } }),
    { strikerId: 2, nonStrikerId: 1, bowlerId: null })
})

test('brings in the next batter after a wicket', () => {
  assert.deepEqual(activePlayers(match, card, innings, { ...ball, wicket: true, score: { ...ball.score, wickets: 1 } }),
    { strikerId: 3, nonStrikerId: 2, bowlerId: 20 })
})

test('does not mark players for an old innings or ended match', () => {
  const none = { strikerId: null, nonStrikerId: null, bowlerId: null }
  assert.deepEqual(activePlayers({ ...match, innings: 2 }, card, innings, ball), none)
  assert.deepEqual(activePlayers(match, card, innings, { ...ball, score: { ...ball.score, legalBalls: 120 } }), none)
})
