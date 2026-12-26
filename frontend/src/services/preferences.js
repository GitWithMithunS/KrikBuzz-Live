const PET_KEY = 'krickbuzz.ask-pet-enabled'

/** Reads a browser preference without failing in private storage modes. */
export function readPetPreference() {
  try { return window.localStorage.getItem(PET_KEY) !== 'false' } catch { return true }
}

/** Persists whether this browser shows the Ask companion. */
export function writePetPreference(enabled) {
  try { window.localStorage.setItem(PET_KEY, String(enabled)) } catch { /* Keep the current page choice. */ }
}
