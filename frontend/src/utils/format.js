export function formatScore(value) {
  if (value === null || value === undefined || value === '') {
    return '-'
  }
  return Number(value).toFixed(2)
}

export function formatDateTime(value) {
  if (!value) {
    return '-'
  }
  return String(value).replace('T', ' ').slice(0, 19)
}

export function roleLabel(role) {
  return {
    STUDENT: '学生',
    TEACHER: '教师',
    ADMIN: '管理员',
  }[role] || role
}
