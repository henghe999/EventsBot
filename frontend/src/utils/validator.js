export function required(value, label) {
  if (!String(value ?? '').trim()) {
    throw new Error(`${label}不能为空`)
  }
}

export function isPasswordValid(value) {
  return /^(?=.*[A-Za-z])(?=.*\d).{8,32}$/.test(String(value || ''))
}

export function passwordRule(value) {
  if (!isPasswordValid(value)) {
    throw new Error('密码需为 8-32 位且同时包含字母和数字')
  }
}

export function usernameRule(value) {
  const trimmed = String(value || '').trim()
  if (!/^[A-Za-z0-9_.-]{4,64}$/.test(trimmed)) {
    throw new Error('用户名需为 4-64 位字母、数字或下划线')
  }
}
