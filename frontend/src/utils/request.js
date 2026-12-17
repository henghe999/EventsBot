import axios from 'axios'
import { clearSession, sessionState } from '../store/session'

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
    if (payload.code !== 0) {
      return Promise.reject({ code: payload.code, message: payload.message, data: payload.data })
    }
    return payload.data
  },
  (error) => {
    const status = error?.response?.status
    if (status === 401) {
      clearSession()
      if (window.location.pathname !== '/login') {
        window.location.href = '/login'
      }
    }
    return Promise.reject(error?.response?.data || { message: error.message || '请求失败' })
  },
)

export default request
