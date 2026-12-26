import assert from 'node:assert/strict'
import { Buffer } from 'node:buffer'
import test from 'node:test'
import { applicationServerKey } from './pushEncoding.js'

/** Decodes a URL-safe uncompressed VAPID key for browser subscriptions. */
test('converts the public VAPID key into subscription bytes', () => {
  const bytes = Uint8Array.from([4, ...Array(64).fill(9)])
  const encoded = Buffer.from(bytes).toString('base64url')
  assert.deepEqual(applicationServerKey(encoded), bytes)
})
