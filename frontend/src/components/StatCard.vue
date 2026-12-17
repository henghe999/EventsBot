<script setup>
defineProps({
  title: {
    type: String,
    default: '',
  },
  value: {
    type: [String, Number],
    default: '-',
  },
  hint: {
    type: String,
    default: '',
  },
})
</script>

<template>
  <div class="stat-card surface">
    <h3>{{ title }}</h3>
    <div class="stat-value">{{ value }}</div>
    <div class="subtle" style="margin-top: 8px">{{ hint }}</div>
  </div>
</template>
