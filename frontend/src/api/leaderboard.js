import request from '../utils/request'

export function fetchGlobalLeaderboard(params) {
  return request.get('/leaderboard/global', { params })
}

export function fetchClassLeaderboard(classId, params) {
  return request.get(`/leaderboard/class/${classId}`, { params })
}
