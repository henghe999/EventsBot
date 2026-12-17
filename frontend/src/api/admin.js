import request from '../utils/request'

export function createTeacher(data) {
  return request.post('/admin/teachers', data)
}

export function fetchTeachers(params) {
  return request.get('/admin/teachers', { params })
}

export function updateTeacherStatus(teacherId, data) {
  return request.put(`/admin/teachers/${teacherId}/status`, data)
}

export function createClass(data) {
  return request.post('/admin/classes', data)
}

export function updateClass(classId, data) {
  return request.put(`/admin/classes/${classId}`, data)
}

export function fetchConfigs() {
  return request.get('/admin/configs')
}

export function updateConfig(key, data) {
  return request.put(`/admin/configs/${key}`, data)
}
