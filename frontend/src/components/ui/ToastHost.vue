<script setup>
import { X } from '@lucide/vue'
import { removeToast, toastState } from '../../store/toast'
</script>

<template>
  <Teleport to="body">
    <div v-if="toastState.items.length" class="toast-host" aria-live="polite">
      <div v-for="item in toastState.items" :key="item.id" class="toast-item" :class="`tone-${item.type}`">
        <span class="tile toast-mark" :class="item.type === 'success' ? 'tile-green' : item.type === 'error' ? 'tile-gray' : 'tile-ink'">
          {{ item.type === 'success' ? '✓' : item.type === 'error' ? '!' : '·' }}
        </span>
        <span class="toast-text">{{ item.message }}</span>
        <button type="button" class="toast-close" aria-label="关闭提示" @click="removeToast(item.id)">
          <X class="icon-xs" />
        </button>
      </div>
    </div>
  </Teleport>
</template>

<style scoped>
.toast-host {
  position: fixed;
  top: 18px;
  right: 18px;
  z-index: 100;
  display: grid;
  gap: 8px;
  max-width: min(380px, calc(100vw - 32px));
}

.toast-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 11px 14px;
  background: var(--paper);
  border: 1.5px solid var(--ink);
  border-radius: var(--radius-band);
  color: var(--ink);
  font-size: 13px;
  font-weight: 700;
  animation: subtle-rise 160ms ease-out;
}

.toast-item.tone-error {
  border-color: var(--danger-ink);
  background: var(--danger-bg);
  color: var(--danger-ink);
}

.toast-mark {
  width: 20px;
  height: 20px;
  font-size: 11px;
}

.toast-text {
  flex: 1;
  min-width: 0;
  word-break: break-word;
}

.toast-close {
  width: 24px;
  height: 24px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  color: inherit;
  opacity: 0.7;
}

.toast-close:hover {
  opacity: 1;
}

@media (max-width: 640px) {
  .toast-host {
    top: 12px;
    left: 16px;
    right: 16px;
    max-width: none;
  }
}
</style>
