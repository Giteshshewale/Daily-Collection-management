export const listenNotifications = (_userId, callback) => {
  queueMicrotask(() => callback([]))
  return () => {}
}

export const markNotificationRead = async () => null

export default { listenNotifications, markNotificationRead }
