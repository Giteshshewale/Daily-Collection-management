import { getStoredUser } from './apiClient'

export const auth = {
  get currentUser() {
    const user = getStoredUser()
    return user ? { uid: user.userId || user.id, ...user } : null
  },
}
