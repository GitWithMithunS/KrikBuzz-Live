import { useEffect, useId, useRef, useState } from 'react'

/** Keeps account details and sign out together in the site header. */
export function ProfileMenu({ user, onSignOut, onSettings }) {
  const [open, setOpen] = useState(false)
  const root = useRef(null)
  const trigger = useRef(null)
  const panelId = useId()

  /** Closes the profile when the fan clicks elsewhere or presses Escape. */
  useEffect(() => {
    if (!open) return undefined
    const outside = (event) => {
      if (!root.current?.contains(event.target)) setOpen(false)
    }
    const escape = (event) => {
      if (event.key === 'Escape') {
        setOpen(false)
        trigger.current?.focus()
      }
    }
    document.addEventListener('pointerdown', outside)
    document.addEventListener('keydown', escape)
    return () => {
      document.removeEventListener('pointerdown', outside)
      document.removeEventListener('keydown', escape)
    }
  }, [open])

  return <div className="profile-menu" ref={root}>
    <button type="button" className="profile-trigger" ref={trigger} aria-label={`Profile: ${user.name}`} aria-expanded={open} aria-controls={open ? panelId : undefined} onClick={() => setOpen(!open)}>
      <span className="avatar small" aria-hidden="true">{user.name?.slice(0, 1).toUpperCase()}</span>
      <span className="profile-name">{user.name}</span>
      <span className="profile-chevron" aria-hidden="true">⌄</span>
    </button>
    {open && <div className="profile-popover" id={panelId}>
      <div className="profile-identity"><strong>{user.name}</strong><small>{user.role} account</small></div>
      <button type="button" onClick={() => { setOpen(false); onSettings() }}>Settings</button>
      <button type="button" onClick={onSignOut}>Sign out</button>
    </div>}
  </div>
}
