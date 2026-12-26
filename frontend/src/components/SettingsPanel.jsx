/** Groups account preferences in a page opened from the profile menu. */
export function SettingsPanel({ user, push, petEnabled, onPetToggle, alerts, onBack }) {
  const pushDetail = {
    loading: 'Checking this browser and server…',
    unsupported: 'Background push is unavailable in this browser. Use HTTPS, or install the app to the Home Screen on iPhone.',
    unconfigured: 'Background push is not configured on the server yet.',
    error: push.error || 'Could not check notification settings.',
    ready: push.enabled ? 'Wicket alerts can arrive when this app is in the background or closed.' : 'Get wicket alerts even when the match page is closed.',
  }[push.status]

  return <section className="settings-page" aria-labelledby="settings-title">
    <div className="settings-heading"><div><span className="eyebrow">YOUR ACCOUNT</span><h2 id="settings-title">Settings</h2><p>{user.name}</p></div><button type="button" className="outline-button" onClick={onBack}>Back to match</button></div>
    <div className="settings-card"><div><h3>Background wicket notifications</h3><p>{pushDetail}</p><small>Permission applies to this browser and device. Notifications need an internet connection.</small></div><button type="button" className="settings-switch" role="switch" aria-checked={push.enabled} disabled={push.status !== 'ready' || push.busy} onClick={push.toggle}>{push.busy ? 'Saving…' : push.enabled ? 'On' : 'Off'}</button></div>
    {push.error && push.status === 'ready' && <p className="settings-error" role="alert">{push.error}</p>}
    <div className="settings-card"><div><h3>Ask the Match companion</h3><p>Show the animated cricket ball assistant on match pages.</p></div><button type="button" className="settings-switch" role="switch" aria-checked={petEnabled} onClick={onPetToggle}>{petEnabled ? 'On' : 'Off'}</button></div>
    <div className="settings-card"><div><h3>In-app wicket alerts</h3><p>Show a small notice when a wicket falls while this page is open.</p></div><button type="button" className="settings-switch" role="switch" aria-checked={alerts.enabled} onClick={alerts.toggle}>{alerts.enabled ? 'On' : 'Off'}</button></div>
  </section>
}
