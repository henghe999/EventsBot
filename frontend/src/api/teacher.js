import request from '../utils/request'

export function uploadQuestions(formData) {
  return request.post('/teacher/questions/import', formData, {
    headers: { 'Content-Type': 'multipart/form-data' },
    timeout: 300000,
  })
}

export function fetchQuestions(params) {
  return request.get('/teacher/questions', { params })
}

export function updateQuestionStatus(id, data) {
  return request.put(`/teacher/questions/${id}/status`, data)
}

export function fetchImportBatch(batchId) {
  return request.get(`/teacher/question-imports/${batchId}`)
}

export function fetchTeacherClasses() {
  return request.get('/teacher/classes')
}

export function fetchClassStudents(classId, params) {
  return request.get(`/teacher/classes/${classId}/students`, { params })
}

export function fetchStudentRatingDetail(studentId) {
  return request.get(`/teacher/students/${studentId}/rating`)
}

export function fetchStudentSessionResult(studentId, sessionId) {
  return request.get(`/teacher/students/${studentId}/sessions/${sessionId}/result`)
}

export function updateStudentStatus(studentId, data) {
  return request.put(`/teacher/students/${studentId}/status`, data)
}

export function resetStudentPassword(studentId, data) {
  return request.post(`/teacher/students/${studentId}/reset-password`, data)
}
