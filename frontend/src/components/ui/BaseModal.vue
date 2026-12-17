<script setup>
import { onBeforeUnmount, watch } from 'vue'
import { X } from '@lucide/vue'

const props = defineProps({
  open: {
    type: Boolean,
    default: false,
  },
  title: {
    type: String,
    default: '',
  },
  subtitle: {
    type: String,
    default: '',
  },
  maxWidth: {
    type: String,
    default: '480px',
  },
  closable: {
    type: Boolean,
    default: true,
  },
})

const emit = defineEmits(['close'])

function handleClose() {
  if (props.closable) {
    emit('close')
  }
}

function handleKeydown(event) {
  if (event.key === 'Escape' && props.open && props.closable) {
    emit('close')
  }
}

watch(
  () => props.open,
  (isOpen) => {
    if (isOpen) {
      window.addEventListener('keydown', handleKeydown)
      document.body.style.overflow = 'hidden'
    } else {
      window.removeEventListener('keydown', handleKeydown)
      document.body.style.overflow = ''
    }
  },
)

onBeforeUnmount(() => {
  window.removeEventListener('keydown', handleKeydown)
  document.body.style.overflow = ''
})
</script>

<template>
  <Teleport to="body">
    <div v-if="open" class="modal-scrim" role="dialog" aria-modal="true" :aria-label="title" @click.self="handleClose">
      <div class="modal-panel" :style="{ maxWidth }">
        <header class="modal-header">
          <div class="modal-heading">
            <h3 class="modal-title">{{ title }}</h3>
            <p v-if="subtitle" class="caption-text">{{ subtitle }}</p>
          </div>
          <button v-if="closable" type="button" class="modal-close" aria-label="关闭弹窗" @click="handleClose">
            <X class="icon-sm" />
          </button>
        </header>

        <div class="modal-body">
          <slot />
        </div>

        <footer v-if="$slots.footer" class="modal-footer">
          <slot name="footer" />
        </footer>
      </div>
    </div>
  </Teleport>
</template>

<style scoped>
.modal-scrim {
  position: fixed;
  inset: 0;
  z-index: 80;
  background: rgba(18, 18, 19, 0.38);
  display: grid;
  place-items: center;
  padding: 16px;
}

.modal-panel {
  width: 100%;
  max-height: calc(100vh - 32px);
  background: var(--paper);
  border: 1.5px solid var(--ink);
  border-radius: var(--radius-card);
  display: flex;
  flex-direction: column;
  overflow: hidden;
  animation: subtle-rise 160ms ease-out;
}

.modal-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  padding: 18px 20px 14px;
  border-bottom: 1px solid var(--rule);
}

.modal-heading {
  display: grid;
  gap: 4px;
  min-width: 0;
}

.modal-title {
  font-size: 17px;
  font-weight: 800;
  color: var(--ink);
}

.modal-close {
  width: 34px;
  height: 34px;
  border-radius: var(--radius-pill);
  border: 1px solid var(--rule);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  color: var(--ink);
  flex-shrink: 0;
}

.modal-close:hover {
  border-color: var(--ink);
  background: var(--paper-subtle);
}

.modal-body {
  padding: 18px 20px;
  overflow-y: auto;
  min-width: 0;
}

.modal-footer {
  padding: 14px 20px 18px;
  border-top: 1px solid var(--rule);
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 10px;
  flex-wrap: wrap;
}
</style>
