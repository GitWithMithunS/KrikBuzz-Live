import { useEffect, useRef, useState } from 'react'
import { createPortal } from 'react-dom'

const STORAGE_KEY = 'krickbuzz.ask-mascot-position'
const SIZE = 68
const EDGE = 8

/** Keeps the mascot fully inside the visible window. */
function clampPosition(position) {
  return {
    x: Math.max(EDGE, Math.min(position.x, window.innerWidth - SIZE - EDGE)),
    y: Math.max(EDGE, Math.min(position.y, window.innerHeight - SIZE - EDGE)),
  }
}

/** Restores a relative position so it also works on a different screen size. */
function initialPosition() {
  try {
    const saved = JSON.parse(window.localStorage.getItem(STORAGE_KEY))
    if (Number.isFinite(saved?.x) && Number.isFinite(saved?.y)) {
      return clampPosition({ x: saved.x * window.innerWidth, y: saved.y * window.innerHeight })
    }
  } catch { /* Storage can be disabled or contain an older value. */ }
  return clampPosition({ x: window.innerWidth - SIZE - 18, y: window.innerHeight - SIZE - 24 })
}

/** A small draggable companion for Ask the Match. */
export function AskMascot({ mood, onOpen }) {
  const [position, setPosition] = useState(initialPosition)
  const [dragging, setDragging] = useState(false)
  const [tapped, setTapped] = useState(false)
  const drag = useRef(null)
  const moved = useRef(false)

  /** Repositions the companion when the viewport changes. */
  useEffect(() => {
    const fit = () => setPosition((current) => clampPosition(current))
    window.addEventListener('resize', fit)
    return () => window.removeEventListener('resize', fit)
  }, [])

  /** Clears the short greeting after the mascot is tapped. */
  useEffect(() => {
    if (!tapped) return undefined
    const timer = window.setTimeout(() => setTapped(false), 1800)
    return () => window.clearTimeout(timer)
  }, [tapped])

  /** Saves the position across visits without storing any match data. */
  const save = (next) => {
    try {
      window.localStorage.setItem(STORAGE_KEY, JSON.stringify({ x: next.x / window.innerWidth, y: next.y / window.innerHeight }))
    } catch { /* Dragging still works when storage is unavailable. */ }
  }

  /** Begins a mouse or touch drag on the mascot itself. */
  const pointerDown = (event) => {
    if (event.button !== 0) return
    drag.current = { id: event.pointerId, x: event.clientX, y: event.clientY, origin: position }
    moved.current = false
    setDragging(true)
    event.currentTarget.setPointerCapture(event.pointerId)
  }

  /** Moves the mascot without moving the page on touch screens. */
  const pointerMove = (event) => {
    if (drag.current?.id !== event.pointerId) return
    const dx = event.clientX - drag.current.x
    const dy = event.clientY - drag.current.y
    if (Math.hypot(dx, dy) > 5) moved.current = true
    if (moved.current) setPosition(clampPosition({ x: drag.current.origin.x + dx, y: drag.current.origin.y + dy }))
  }

  /** Finishes the drag and remembers where the user left the mascot. */
  const pointerUp = (event) => {
    if (drag.current?.id !== event.pointerId) return
    const next = clampPosition({
      x: drag.current.origin.x + event.clientX - drag.current.x,
      y: drag.current.origin.y + event.clientY - drag.current.y,
    })
    if (moved.current) { setPosition(next); save(next) }
    drag.current = null
    setDragging(false)
  }

  /** Supports moving the mascot without a pointer device. */
  const keyDown = (event) => {
    const steps = { ArrowLeft: [-24, 0], ArrowRight: [24, 0], ArrowUp: [0, -24], ArrowDown: [0, 24] }
    if (!steps[event.key]) return
    event.preventDefault()
    setPosition((current) => {
      const next = clampPosition({ x: current.x + steps[event.key][0], y: current.y + steps[event.key][1] })
      save(next)
      return next
    })
  }

  /** Opens the question field on a tap, while a completed drag only moves the mascot. */
  const click = () => {
    if (moved.current) { moved.current = false; return }
    setTapped(true)
    onOpen()
  }

  const message = mood === 'thinking' ? 'Checking the match…' : mood === 'ready' ? 'Your answer is ready!' : mood === 'error' ? 'Let’s try again.' : mood === 'wicket' ? 'Howzat! A wicket!' : mood === 'curious' ? 'What would you like to know?' : tapped ? 'Let’s talk cricket!' : ''
  return createPortal(<div className={`ask-mascot ask-mascot--${mood} ${dragging ? 'ask-mascot--dragging' : ''} ${tapped ? 'ask-mascot--tapped' : ''} ${position.x < window.innerWidth / 2 ? 'ask-mascot--left' : 'ask-mascot--right'} ${position.y < 90 ? 'ask-mascot--top' : ''}`} style={{ left: position.x, top: position.y }}>
    {message && <span className="ask-mascot-bubble" aria-hidden="true">{message}</span>}
    <button type="button" className="ask-mascot-button" aria-label="Match Buddy. Tap to ask a question. Drag or use arrow keys to move." onPointerDown={pointerDown} onPointerMove={pointerMove} onPointerUp={pointerUp} onPointerCancel={pointerUp} onKeyDown={keyDown} onClick={click}>
      <span className="ask-mascot-spark ask-mascot-spark--one" aria-hidden="true">✦</span>
      <span className="ask-mascot-spark ask-mascot-spark--two" aria-hidden="true">✦</span>
      <span className="ask-mascot-hand ask-mascot-hand--left" aria-hidden="true" />
      <span className="ask-mascot-hand ask-mascot-hand--right" aria-hidden="true" />
      <span className="ask-mascot-face" aria-hidden="true"><span className="ask-mascot-seam" /><span className="ask-mascot-eyes"><i /><i /></span><span className="ask-mascot-cheeks"><i /><i /></span><span className="ask-mascot-mouth" /></span>
    </button>
  </div>, document.body)
}
