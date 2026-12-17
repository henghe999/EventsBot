export function required(value, label) {
  if (!String(value || '').trim()) {
    throw new Error(`${label}不能为空`)
  }
}

export function passwordRule(value) {
  const valid = /^(?=.*[A-Za-z])(?=.*\d).{8,32}$/.test(String(value || ''))
  if (!valid) {
    throw new Error('密码需为 8-32 位且至少包含字母和数字')
  }
}
