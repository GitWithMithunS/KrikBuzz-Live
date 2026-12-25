import assert from 'node:assert/strict'
import test from 'node:test'
import { groupOvers } from './overFeed.js'

test('separates match cycles and innings and sums only stored deliveries', () => {
  const score = { runs: 9, wickets: 1, overs: '1.0' }
  const balls = [
    { seq: 1, cycle: 1, innings: 1, over: 0, ball: 1, totalRuns: 4, wicket: false, legalDelivery: true, score },
    { seq: 2, cycle: 1, innings: 1, over: 0, ball: 2, totalRuns: 0, wicket: true, legalDelivery: true, score },
    { seq: 3, cycle: 1, innings: 2, over: 0, ball: 1, totalRuns: 1, wicket: false, legalDelivery: true, score },
    { seq: 4, cycle: 2, innings: 1, over: 0, ball: 1, totalRuns: 2, wicket: false, legalDelivery: true, score },
  ]
  const overs = groupOvers(balls)
  assert.deepEqual(overs.map((over) => [over.cycle, over.innings, over.runs, over.wickets]), [
    [2, 1, 2, 0], [1, 2, 1, 0], [1, 1, 4, 1],
  ])
})

test('counts a complete over by legal balls even with a wide', () => {
  const balls = Array.from({ length: 7 }, (_, index) => ({
    seq: index + 1, cycle: 1, innings: 1, over: 0, ball: index + 1,
    totalRuns: 1, wicket: false, legalDelivery: index !== 2, score: { runs: index + 1, wickets: 0, overs: '1.0' },
  }))
  const [over] = groupOvers(balls)
  assert.equal(over.complete, true)
  assert.equal(over.runs, 7)
})
