<script setup>
import { computed } from 'vue'
import { TrendingUp } from '@lucide/vue'
import { formatScore } from '../utils/format'

const props = defineProps({
  rating: {
    type: [Number, String],
    default: 0,
  },
  maxRating: {
    type: [Number, String],
    default: 3000,
  },
  rank: {
    type: [Number, String],
    default: '-',
  },
  delta: {
    type: [Number, String],
    default: null,
  },
  label: {
    type: String,
    default: '当前 Rating',
  },
})

const numericRating = computed(() => Number(props.rating) || 0)
const numericMax = computed(() => Math.max(1, Number(props.maxRating) || 3000))
const percent = computed(() => Math.min(100, Math.max(0, (numericRating.value / numericMax.value) * 100)))
const dashArray = computed(() => `${percent.value} ${100 - percent.value}`)
const deltaText = computed(() => {
  if (props.delta === null || props.delta === undefined || props.delta === '') {
    return 'Δ -'
  }
  const value = Number(props.delta) || 0
  return `${value >= 0 ? 'Δ +' : 'Δ '}${formatScore(value)}`
})
</script>

<template>
  <div class="rating-dial">
    <div class="rating-dial-ring">
      <svg viewBox="0 0 42 42" role="img" :aria-label="`${label} ${formatScore(numericRating)}`">
        <circle class="rating-dial-track" cx="21" cy="21" r="15.9" />
        <circle class="rating-dial-progress" cx="21" cy="21" r="15.9" :stroke-dasharray="dashArray" />
      </svg>
      <div class="rating-dial-core">
        <span>{{ formatScore(numericRating) }}</span>
        <small>/ {{ formatScore(numericMax) }}</small>
      </div>
    </div>
    <div class="rating-dial-info">
      <div class="panel-title">{{ label }}</div>
      <div class="rating-dial-rank"># {{ rank || '-' }}</div>
      <div class="rating-dial-delta">
        <TrendingUp class="icon-sm" />
        <span>{{ deltaText }}</span>
      </div>
    </div>
  </div>
</template>
