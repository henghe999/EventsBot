import { reactive } from 'vue'

let seed = 1

export const toastState = reactive({
  items: [],
})

export function pushToast(message, type = 'info', duration = 3000) {
  if (!message) {
    return
  }
  const id = seed++
  toastState.items.push({ id, message: String(message), type })
  if (duration > 0) {
    setTimeout(() => removeToast(id), duration)
  }
}

export function removeToast(id) {
  const index = toastState.items.findIndex((item) => item.id === id)
  if (index >= 0) {
    toastState.items.splice(index, 1)
  }
}

export const toast = {
  success: (msg, duration = 2800) => pushToast(msg, 'success', duration),
  error: (msg, duration = 4000) => pushToast(msg, 'error', duration),
  info: (msg, duration = 2600) => pushToast(msg, 'info', duration),
}
