import { reactive } from 'vue'
import { clearToken, clearUser, getToken, getUser, saveToken, saveUser } from '../utils/token'

export const sessionState = reactive({
  token: getToken(),
  user: getUser(),
})

export function setSession(payload) {
  sessionState.token = payload.accessToken
  sessionState.user = payload.user
  saveToken(payload.accessToken)
  saveUser(payload.user)
}

export function setUser(user) {
  sessionState.user = user
  saveUser(user)
}

export function clearSession() {
  sessionState.token = ''
  sessionState.user = null
  clearToken()
  clearUser()
}
