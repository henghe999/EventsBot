<script setup>
defineProps({
  label: {
    type: String,
    default: 'A',
  },
  value: {
    type: [String, Number],
    default: '',
  },
  tone: {
    type: String,
    default: 'brand',
  },
})
</script>

<template>
  <div class="matrix-mark" :class="`tone-${tone}`" aria-hidden="true">
    <span class="matrix-cell">{{ label }}</span>
    <span class="matrix-cell">{{ value || 'λ' }}</span>
    <span class="matrix-cell">rank</span>
    <span class="matrix-cell">Δ</span>
  </div>
</template>
