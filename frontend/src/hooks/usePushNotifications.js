import { useEffect, useState } from 'react'
import { disablePush, enablePush, pushWanted, savePushWanted, supportsPush, syncPush } from '../services/push'
import { request } from '../services/api'

/** Holds this device's push state and the operator's VAPID availability. */
export function usePushNotifications(session) {
  const [status, setStatus] = useState('loading')
  const [publicKey, setPublicKey] = useState('')
  const [enabled, setEnabled] = useState(false)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  /** Reads server configuration and repairs an opted-in subscription after login. */
  useEffect(() => {
    let active = true
    const check = async () => {
      if (!session) { if (active) { setStatus('signed-out'); setEnabled(false) }; return }
      if (!supportsPush()) { if (active) { setStatus('unsupported'); setEnabled(false) }; return }
      if (active) setStatus('loading')
      try {
        const config = await request('/api/push/config')
        if (!active) return
        if (!config.enabled) { setStatus('unconfigured'); setEnabled(false); return }
        setPublicKey(config.publicKey)
        if (pushWanted() && Notification.permission === 'granted') {
          const subscribed = await syncPush(session.token)
          if (active) setEnabled(subscribed)
          if (!subscribed) savePushWanted(false)
        } else if (active) setEnabled(false)
        if (active) setStatus('ready')
      } catch (failure) { if (active) { setStatus('error'); setError(failure.message) } }
    }
    check()
    return () => { active = false }
  }, [session])

  /** Changes the device subscription only after a direct user action. */
  const toggle = async () => {
    if (busy || status !== 'ready' || !session) return
    setBusy(true)
    setError('')
    try {
      if (enabled) await disablePush(session.token)
      else await enablePush(session.token, publicKey)
      setEnabled(!enabled)
    } catch (failure) { setError(failure.message) }
    finally { setBusy(false) }
  }

  return { status, enabled, busy, error, toggle }
}
