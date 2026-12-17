import request from '../utils/request'

export function startQuiz() {
  return request.post('/quiz/start')
}

export function fetchCurrentQuestion(sessionId) {
  return request.get(`/quiz/sessions/${sessionId}/current`)
}

export function submitAnswer(sessionId, data) {
  return request.post(`/quiz/sessions/${sessionId}/answers`, data)
}

export function finishQuizSession(sessionId) {
  return request.post(`/quiz/sessions/${sessionId}/finish`)
}

export function fetchQuizResult(sessionId) {
  return request.get(`/quiz/sessions/${sessionId}/result`)
}

export function fetchQuizSessions(params) {
  return request.get('/quiz/sessions', { params })
}
