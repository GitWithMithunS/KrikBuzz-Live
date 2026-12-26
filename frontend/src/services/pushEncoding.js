/** Converts the VAPID public key into bytes expected by PushManager. */
export function applicationServerKey(value) {
  const base64 = value.replaceAll('-', '+').replaceAll('_', '/')
  const decoded = atob(base64.padEnd(Math.ceil(base64.length / 4) * 4, '='))
  return Uint8Array.from(decoded, (character) => character.charCodeAt(0))
}
