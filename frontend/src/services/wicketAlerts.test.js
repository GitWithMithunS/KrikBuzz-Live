import test from 'node:test'
import assert from 'node:assert/strict'
import { advanceWicketCursor, newWickets, wicketAlert } from './wicketAlerts.js'

test('alerts only for wickets beyond the displayed sequence', () => {
  const items = [{ seq: 9, wicket: true }, { seq: 10, wicket: false }, { seq: 11, wicket: true }]
  assert.deepEqual(newWickets(items, 9), [items[2]])
  assert.deepEqual(newWickets(items, 11), [])
})

test('initial history is silent and replayed sequences do not alert twice', () => {
  const old = { seq: 8, wicket: true }
  const fresh = { seq: 9, wicket: true }
  const start = advanceWicketCursor({ matchId: null, ready: false, seq: 0 }, 'demo', 'loading', [])
  const history = advanceWicketCursor(start.cursor, 'demo', 'connecting', [old])
  assert.deepEqual(history.wickets, [])
  const live = advanceWicketCursor(history.cursor, 'demo', 'live', [old, fresh])
  assert.deepEqual(live.wickets, [fresh])
  assert.deepEqual(advanceWicketCursor(live.cursor, 'demo', 'live', [old, fresh]).wickets, [])
})

test('wicket text uses committed score and dismissal', () => {
  assert.deepEqual(wicketAlert({ cycle: 4, innings: 2, wicketKind: 'CAUGHT', score: { runs: 96, wickets: 3 } }), {
    title: 'Wicket! 96/3', body: 'Match 4 · Innings 2 · caught',
  })
})
