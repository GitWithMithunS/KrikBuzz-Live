import test from 'node:test'
import assert from 'node:assert/strict'
import { predictionTarget } from './predictionTarget.js'

test('no match keeps the form safe while the backend is unavailable', () => {
  assert.deepEqual(predictionTarget(null, undefined), { innings: 1, over: 0 })
})

test('a started over suggests the following over', () => {
  const match = { cycle: 2, format: 'ODI', innings: 1, score: { legalBalls: 15 } }
  const lastBall = { cycle: 2, innings: 1, over: 2 }
  assert.deepEqual(predictionTarget(match, lastBall), { innings: 1, over: 3 })
})

test('the end of first innings suggests second innings over one', () => {
  const match = { cycle: 1, format: 'T20', innings: 1, score: { legalBalls: 120 } }
  assert.deepEqual(predictionTarget(match), { innings: 2, over: 0 })
})
