<script setup>
import { computed } from 'vue'
import { Clock3, Gauge, Layers3, Sigma } from '@lucide/vue'

const props = defineProps({
  itemNo: {
    type: [Number, String],
    default: '-',
  },
  totalItems: {
    type: [Number, String],
    default: 20,
  },
  answeredItems: {
    type: [Number, String],
    default: 0,
  },
  secondsElapsed: {
    type: Number,
    default: 0,
  },
  chapterCode: {
    type: String,
    default: '-',
  },
  difficultyLevel: {
    type: [Number, String],
    default: '-',
  },
})

const timeLabel = computed(() => {
  if (props.secondsElapsed <= 60) {
    return '满时间分'
  }
  if (props.secondsElapsed <= 240) {
    return '时间分衰减中'
  }
  return '仅保留对错分'
})

const timeTone = computed(() => {
  if (props.secondsElapsed <= 60) {
    return 'success'
  }
  if (props.secondsElapsed <= 240) {
    return 'accent'
  }
  return 'danger'
})

const timeScorePreview = computed(() => {
  if (props.secondsElapsed <= 60) {
    return 25
  }
  if (props.secondsElapsed <= 240) {
    return Math.max(0, Math.round((25 * (240 - props.secondsElapsed)) / 180))
  }
  return 0
})
</script>

<template>
  <div class="status-strip">
    <div class="status-chip primary">
      <Gauge class="icon-sm" />
      <span>第 {{ itemNo || '-' }} / {{ totalItems || 20 }} 题</span>
    </div>
    <div class="status-chip">
      <Layers3 class="icon-sm" />
      <span>已完成 {{ answeredItems || 0 }}</span>
    </div>
    <div class="status-chip">
      <Sigma class="icon-sm" />
      <span>{{ chapterCode || '-' }} · 难度 {{ difficultyLevel || '-' }}</span>
    </div>
    <div class="status-chip" :class="timeTone">
      <Clock3 class="icon-sm" />
      <span>{{ secondsElapsed }}s · {{ timeLabel }} · +{{ timeScorePreview }}</span>
    </div>
  </div>
</template>
