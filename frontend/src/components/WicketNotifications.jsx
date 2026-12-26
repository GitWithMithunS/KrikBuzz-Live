/** Shows new wicket notices while the match page is open. */
export function WicketNotifications({ alerts }) {
  return alerts.enabled && alerts.alert && <div className="wicket-toast" role="alert"><span className="wicket-toast-mark" aria-hidden="true">W</span><div><strong>{alerts.alert.title}</strong><span>{alerts.alert.body}</span></div><button type="button" onClick={alerts.dismiss} aria-label="Dismiss wicket alert">×</button></div>
}
