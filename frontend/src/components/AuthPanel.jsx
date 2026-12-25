import { useState } from 'react'
import { request } from '../services/api'

/** Presents signup and login without exposing tokens to other page content. */
export function AuthPanel({ session, onSession }) {
  const [mode, setMode] = useState('login')
  const [form, setForm] = useState({ name: '', email: '', password: '' })
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')

  /** Signs in or creates a fan account through the backend. */
  const submit = async (event) => {
    event.preventDefault()
    setBusy(true)
    setError('')
    setNotice('')
    try {
      const body = mode === 'signup' ? form : { email: form.email, password: form.password }
      const data = await request(`/api/auth/${mode}`, { method: 'POST', body })
      if (mode === 'signup') setNotice(data.message)
      else onSession(data)
      setForm({ name: '', email: '', password: '' })
    } catch (failure) {
      setError(failure.message)
    } finally {
      setBusy(false)
    }
  }

  if (session) return <div className="account-pill"><span className="avatar">{session.user.name?.slice(0, 1).toUpperCase()}</span><span><strong>{session.user.name}</strong><small>{session.user.role}</small></span><button type="button" className="text-button" onClick={() => onSession(null)}>Sign out</button></div>

  return <section className="panel auth-panel" aria-labelledby="auth-title">
    <div className="panel-heading"><div><span className="eyebrow">FAN ACCOUNT</span><h2 id="auth-title">Join the action</h2></div></div>
    <div className="segmented" role="group" aria-label="Account action">
      <button type="button" className={mode === 'login' ? 'selected' : ''} onClick={() => setMode('login')}>Log in</button>
      <button type="button" className={mode === 'signup' ? 'selected' : ''} onClick={() => setMode('signup')}>Sign up</button>
    </div>
    <form onSubmit={submit} className="form-stack">
      {mode === 'signup' && <label>Name<input required maxLength="80" autoComplete="name" value={form.name} onChange={(event) => setForm({ ...form, name: event.target.value })} /></label>}
      <label>Email<input required type="email" autoComplete="email" value={form.email} onChange={(event) => setForm({ ...form, email: event.target.value })} /></label>
      <label>Password<input required type="password" minLength="8" autoComplete={mode === 'signup' ? 'new-password' : 'current-password'} value={form.password} onChange={(event) => setForm({ ...form, password: event.target.value })} /></label>
      {error && <p className="form-error" role="alert">{error}</p>}
      {notice && <p className="form-note" role="status">{notice}</p>}
      <button className="primary-button" disabled={busy}>{busy ? 'Please wait…' : mode === 'login' ? 'Log in' : 'Create account'}</button>
    </form>
  </section>
}
