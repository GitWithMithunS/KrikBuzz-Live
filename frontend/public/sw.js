/* Displays wicket pushes while the match page is in the background or closed. */
self.addEventListener('push', (event) => {
  event.waitUntil((async () => {
    let message
    try { message = event.data?.json() } catch { return }
    if (!message || message.matchId !== 'demo' || !Number.isSafeInteger(message.seq)) return
    const windows = await self.clients.matchAll({ type: 'window', includeUncontrolled: true })
    if (windows.some((client) => client.visibilityState === 'visible')) return
    await self.registration.showNotification(String(message.title || 'Wicket!'), {
      body: String(message.body || 'A wicket has fallen in the live match.'),
      tag: `krickbuzz-wicket-${message.seq}`,
      icon: '/icon.svg',
      badge: '/icon.svg',
      data: { url: '/', seq: message.seq },
    })
  })())
})

/* Returns the fan to the match centre when a wicket notification is opened. */
self.addEventListener('notificationclick', (event) => {
  event.notification.close()
  event.waitUntil((async () => {
    const windows = await self.clients.matchAll({ type: 'window', includeUncontrolled: true })
    const client = windows[0]
    if (client) {
      const matchPage = await client.navigate('/')
      return matchPage?.focus()
    }
    return self.clients.openWindow(event.notification.data?.url || '/')
  })())
})
