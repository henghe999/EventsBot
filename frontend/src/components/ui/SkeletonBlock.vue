<script setup>
defineProps({
  rows: {
    type: Number,
    default: 3,
  },
  height: {
    type: String,
    default: '16px',
  },
})
</script>

<template>
  <div class="skeleton-stack" aria-busy="true" aria-label="加载中">
    <div v-for="idx in rows" :key="idx" class="skeleton-bar" :style="{ height, width: idx === rows ? '68%' : '100%' }"></div>
  </div>
</template>

<style scoped>
.skeleton-stack {
  display: grid;
  gap: 10px;
}

.skeleton-bar {
  background: var(--field);
  border-radius: 4px;
  animation: sk-pulse 1.2s ease-in-out infinite;
}

@keyframes sk-pulse {
  0%,
  100% {
    opacity: 0.9;
  }
  50% {
    opacity: 0.45;
  }
}
</style>
