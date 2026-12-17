<script setup>
defineProps({
  title: {
    type: String,
    default: '暂无内容',
  },
  description: {
    type: String,
    default: '',
  },
})
</script>

<template>
  <div class="empty-state">
    <div class="empty-tiles" aria-hidden="true">
      <span class="tile tile-empty empty-tile">–</span>
      <span class="tile tile-empty empty-tile">–</span>
      <span class="tile tile-empty empty-tile">–</span>
    </div>
    <div class="empty-title">{{ title }}</div>
    <p v-if="description" class="caption-text">{{ description }}</p>
    <div v-if="$slots.default" class="empty-actions">
      <slot />
    </div>
  </div>
</template>

<style scoped>
.empty-state {
  padding: 32px 16px;
  text-align: center;
  display: grid;
  justify-items: center;
  gap: 10px;
  border-top: 1px solid var(--rule);
  border-bottom: 1px solid var(--rule);
}

.empty-tiles {
  display: inline-flex;
  gap: 4px;
}

.empty-tile {
  width: 24px;
  height: 24px;
  font-size: 12px;
}

.empty-title {
  font-size: 14px;
  font-weight: 800;
  color: var(--ink);
}

.empty-actions {
  margin-top: 4px;
}
</style>
