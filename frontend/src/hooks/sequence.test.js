import test from 'node:test'
import assert from 'node:assert/strict'
import { appendEvent, eventCursor, latestCursor } from './sequence.js'

test('replay keeps ordered unique balls and caps displayed history', () => {
  let events = []
  for (const seq of [2, 1, 2, 3, 4]) events = appendEvent(events, { seq }, 'seq', 3)
  assert.deepEqual(events.map((event) => event.seq), [2, 3, 4])
  assert.equal(latestCursor(events, 'seq'), 4)
})

test('chat replay reads its nested room sequence', () => {
  const first = { type: 'chat', message: { seq: 5, text: 'hello' } }
  const duplicate = { type: 'chat', message: { seq: 5, text: 'replayed' } }
  assert.equal(eventCursor(first, 'message.seq'), 5)
  assert.deepEqual(appendEvent([first], duplicate, 'message.seq'), [first])
  assert.equal(latestCursor([first], 'message.seq'), 5)
})

test('invalid or missing sequences are ignored', () => {
  assert.deepEqual(appendEvent([], { seq: 0 }, 'seq'), [])
  assert.deepEqual(appendEvent([], { seq: 'not-a-number' }, 'seq'), [])
})
