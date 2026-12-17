<script setup>
defineProps({
  cells: {
    type: Array,
    default: () => [
      { label: 'A', tone: 'green' },
      { label: 'λ', tone: 'yellow' },
      { label: 'R', tone: 'gray' },
      { label: 'I', tone: 'current' },
    ],
  },
  size: {
    type: Number,
    default: 18,
  },
})
</script>

<template>
  <div class="tile-mark" aria-hidden="true">
    <span
      v-for="(cell, index) in cells.slice(0, 4)"
      :key="index"
      class="tile font-slab"
      :class="`tile-${cell.tone || 'empty'}`"
      :style="{ width: `${size}px`, height: `${size}px`, fontSize: `${Math.max(9, Math.round(size * 0.56))}px` }"
    >
      {{ cell.label }}
    </span>
  </div>
</template>

<style scoped>
.tile-mark {
  display: inline-grid;
  grid-template-columns: repeat(2, auto);
  gap: 2px;
  flex-shrink: 0;
}
</style>
