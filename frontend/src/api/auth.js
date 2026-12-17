import request from '../utils/request'

export function login(data) {
  return request.post('/auth/login', data)
}

export function register(data) {
  return request.post('/auth/register', data)
}

export function logout() {
  return request.post('/auth/logout')
}

export function fetchProfile() {
  return request.get('/auth/profile')
}

export function changePassword(data) {
  return request.put('/auth/password', data)
}
