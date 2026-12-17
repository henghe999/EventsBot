import axios from 'axios'
import { clearSession, sessionState } from '../store/session'

let unauthorizedHandler = null

export function setUnauthorizedHandler(handler) {
  unauthorizedHandler = handler
}

const request = axios.create({
  baseURL: '/api/v1',
  timeout: 15000,
})

request.interceptors.request.use((config) => {
  if (sessionState.token) {
    config.headers.Authorization = `Bearer ${sessionState.token}`
  }
  return config
})

request.interceptors.response.use(
  (response) => {
    const payload = response.data
    if (payload && payload.code !== 0) {
      return Promise.reject({
        code: payload.code,
        message: payload.message || '请求失败',
        data: payload.data,
      })
    }
    return payload?.data
  },
  (error) => {
    const status = error?.response?.status
    if (status === 401) {
      clearSession()
      if (unauthorizedHandler) {
        unauthorizedHandler()
      } else if (window.location.pathname !== '/login') {
        window.location.href = '/login'
      }
    }
    return Promise.reject(
      error?.response?.data || {
        message: error?.message || '网络请求失败，请稍后重试',
      },
    )
  },
)

export default request
