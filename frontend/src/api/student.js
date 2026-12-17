import request from '../utils/request'

export function fetchStudentHome() {
  return request.get('/student/home')
}

export function updateStudentSettings(data) {
  return request.put('/student/settings', data)
}
