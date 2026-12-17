export function formatScore(value) {
  if (value === null || value === undefined || value === '') {
    return '–'
  }
  const numeric = Number(value)
  if (Number.isNaN(numeric)) {
    return '–'
  }
  return numeric.toFixed(2)
}

export function formatDelta(value) {
  if (value === null || value === undefined || value === '') {
    return '–'
  }
  const numeric = Number(value)
  if (Number.isNaN(numeric)) {
    return '–'
  }
  const prefix = numeric > 0 ? '+' : ''
  return `${prefix}${numeric.toFixed(2)}`
}

export function formatDateTime(value) {
  if (!value) {
    return '–'
  }
  return String(value).replace('T', ' ').slice(0, 16)
}

export function formatTodayHeader() {
  const now = new Date()
  const weekdays = ['星期日', '星期一', '星期二', '星期三', '星期四', '星期五', '星期六']
  return `${now.getFullYear()} 年 ${now.getMonth() + 1} 月 ${now.getDate()} 日 · ${weekdays[now.getDay()]}`
}

export function roleLabel(role) {
  return (
    {
      STUDENT: '学生',
      TEACHER: '教师',
      ADMIN: '管理员',
    }[role] ||
    role ||
    '未登录'
  )
}

export function sessionStatusLabel(status) {
  return (
    {
      IN_PROGRESS: '进行中',
      COMPLETED: '已完成',
      ABORTED: '已终止',
    }[status] || status || '–'
  )
}

export function questionTypeLabel(type) {
  return (
    {
      CHOICE: '选择题',
      BLANK: '填空题',
    }[type] || type || '–'
  )
}
