import { request } from './api'
import { applicationServerKey } from './pushEncoding'

const PREFERENCE_KEY = 'krickbuzz.background-push-enabled'

/** Returns whether this browser can subscribe to background push. */
export function supportsPush() {
  return 'serviceWorker' in navigator && 'PushManager' in window && 'Notification' in window && window.isSecureContext
}

/** Remembers the user's choice on this device. */
export function pushWanted() {
  try { return window.localStorage.getItem(PREFERENCE_KEY) === 'true' } catch { return false }
}

/** Saves the user's choice after subscription changes succeed. */
export function savePushWanted(enabled) {
  try { window.localStorage.setItem(PREFERENCE_KEY, String(enabled)) } catch { /* Current state remains usable. */ }
}

/** Registers the service worker served from the frontend origin. */
export async function pushRegistration() {
  return navigator.serviceWorker.register('/sw.js', { scope: '/' })
}

/** Binds an existing browser subscription to the current signed-in account. */
export async function syncPush(token) {
  const registration = await pushRegistration()
  const subscription = await registration.pushManager.getSubscription()
  if (subscription) await request('/api/push/subscriptions', { method: 'POST', token, body: subscription.toJSON() })
  return Boolean(subscription)
}

/** Requests permission and stores a new push subscription for this account. */
export async function enablePush(token, publicKey) {
  const permission = await Notification.requestPermission()
  if (permission !== 'granted') throw new Error('Notifications are blocked in browser settings.')
  const registration = await pushRegistration()
  const existing = await registration.pushManager.getSubscription()
  const subscription = existing || await registration.pushManager.subscribe({
    userVisibleOnly: true,
    applicationServerKey: applicationServerKey(publicKey),
  })
  try {
    await request('/api/push/subscriptions', { method: 'POST', token, body: subscription.toJSON() })
  } catch (error) {
    if (!existing) await subscription.unsubscribe()
    throw error
  }
  savePushWanted(true)
}

/** Stops delivery on this device and removes its server subscription. */
export async function disablePush(token) {
  const registration = await pushRegistration()
  const subscription = await registration.pushManager.getSubscription()
  if (subscription) {
    try { await request('/api/push/subscriptions/remove', { method: 'POST', token, body: { endpoint: subscription.endpoint } }) }
    catch { /* Unsubscribing locally still stops this device; the server removes expired endpoints. */ }
    await subscription.unsubscribe()
  }
  savePushWanted(false)
}
