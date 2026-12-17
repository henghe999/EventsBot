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
  width: {
    type: String,
    default: '620px',
  },
})

const emit = defineEmits(['close'])

function handleKeydown(event) {
  if (event.key === 'Escape' && props.open) {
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
    <div v-if="open" class="drawer-scrim" role="dialog" aria-modal="true" :aria-label="title" @click.self="emit('close')">
      <aside class="drawer-panel" :style="{ maxWidth: width }">
        <header class="drawer-header">
          <div class="drawer-heading">
            <h3 class="drawer-title">{{ title }}</h3>
            <p v-if="subtitle" class="caption-text">{{ subtitle }}</p>
          </div>
          <button type="button" class="drawer-close" aria-label="关闭抽屉" @click="emit('close')">
            <X class="icon-sm" />
          </button>
        </header>

        <div class="drawer-body">
          <slot />
        </div>
      </aside>
    </div>
  </Teleport>
</template>

<style scoped>
.drawer-scrim {
  position: fixed;
  inset: 0;
  z-index: 75;
  background: rgba(18, 18, 19, 0.34);
  display: flex;
  justify-content: flex-end;
}

.drawer-panel {
  width: 100%;
  height: 100%;
  background: var(--paper);
  border-left: 1.5px solid var(--ink);
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.drawer-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  padding: 18px 22px 16px;
  border-bottom: 1.5px solid var(--ink);
  background: var(--paper);
  flex-shrink: 0;
}

.drawer-heading {
  display: grid;
  gap: 4px;
  min-width: 0;
}

.drawer-title {
  font-size: 18px;
  font-weight: 800;
  color: var(--ink);
}

.drawer-close {
  width: 36px;
  height: 36px;
  border-radius: var(--radius-pill);
  border: 1px solid var(--rule);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  color: var(--ink);
  flex-shrink: 0;
}

.drawer-close:hover {
  border-color: var(--ink);
  background: var(--paper-subtle);
}

.drawer-body {
  flex: 1;
  overflow-y: auto;
  padding: 20px 22px 32px;
  min-width: 0;
}

@media (max-width: 640px) {
  .drawer-panel {
    border-left: 0;
  }

  .drawer-header,
  .drawer-body {
    padding-left: 16px;
    padding-right: 16px;
  }
}
</style>
