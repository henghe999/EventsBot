<script setup>
import { computed, ref, watch } from 'vue'

const props = defineProps({
  total: {
    type: Number,
    default: 0,
  },
  pageNo: {
    type: Number,
    default: 1,
  },
  pageSize: {
    type: Number,
    default: 20,
  },
  pageSizes: {
    type: Array,
    default: () => [10, 20, 50],
  },
  unitLabel: {
    type: String,
    default: '条',
  },
  showJump: {
    type: Boolean,
    default: false,
  },
  showSize: {
    type: Boolean,
    default: false,
  },
  disabled: {
    type: Boolean,
    default: false,
  },
})

const emit = defineEmits(['update:pageNo', 'update:pageSize', 'change'])

const jumpInput = ref(props.pageNo)

const totalPages = computed(() => Math.max(1, Math.ceil((Number(props.total) || 0) / Math.max(1, props.pageSize))))
const hasData = computed(() => (Number(props.total) || 0) > 0)
const canPrev = computed(() => !props.disabled && hasData.value && props.pageNo > 1)
const canNext = computed(() => !props.disabled && hasData.value && props.pageNo < totalPages.value)

watch(
  () => props.pageNo,
  (val) => {
    jumpInput.value = val
  },
)

function goTo(target) {
  const normalized = Math.min(Math.max(1, Number(target) || 1), totalPages.value)
  jumpInput.value = normalized
  if (normalized === props.pageNo) {
    return
  }
  emit('update:pageNo', normalized)
  emit('change', { pageNo: normalized, pageSize: props.pageSize })
}

function handleSizeChange(event) {
  const nextSize = Number(event.target.value)
  emit('update:pageSize', nextSize)
  emit('update:pageNo', 1)
  emit('change', { pageNo: 1, pageSize: nextSize })
}
</script>

<template>
  <div class="pager-bar">
    <div class="pager-meta tabular-nums">
      <span>共 {{ total || 0 }} {{ unitLabel }}</span>
      <span>第 {{ pageNo }} / {{ totalPages }} 页</span>
    </div>

    <div class="pager-controls">
      <button v-if="showJump" type="button" class="pill-btn sm pill-subtle" :disabled="!canPrev" @click="goTo(1)">
        首页
      </button>
      <button type="button" class="pill-btn sm pill-subtle" :disabled="!canPrev" @click="goTo(pageNo - 1)">
        上一页
      </button>

      <label v-if="showJump" class="pager-field">
        <span>页码</span>
        <input
          v-model.number="jumpInput"
          type="number"
          min="1"
          :max="totalPages"
          :disabled="!hasData || disabled"
          class="pager-input"
          @change="goTo(jumpInput)"
          @keyup.enter="goTo(jumpInput)"
        />
      </label>

      <button type="button" class="pill-btn sm pill-subtle" :disabled="!canNext" @click="goTo(pageNo + 1)">
        下一页
      </button>
      <button v-if="showJump" type="button" class="pill-btn sm pill-subtle" :disabled="!canNext" @click="goTo(totalPages)">
        末页
      </button>

      <label v-if="showSize" class="pager-field">
        <span>每页</span>
        <select :value="pageSize" :disabled="disabled" class="pager-select" @change="handleSizeChange">
          <option v-for="size in pageSizes" :key="size" :value="size">{{ size }}</option>
        </select>
      </label>
    </div>
  </div>
</template>

<style scoped>
.pager-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  padding-top: 12px;
}

.pager-meta {
  display: flex;
  align-items: center;
  gap: 12px;
  font-size: 13px;
  color: var(--ink-2);
  font-weight: 600;
}

.pager-controls {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.pager-field {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  color: var(--ink-2);
  font-weight: 600;
}

.pager-input,
.pager-select {
  min-height: 36px;
  padding: 4px 10px;
  border: 1px solid var(--rule);
  border-radius: var(--radius-key);
  background: var(--paper);
  color: var(--ink);
  font-size: 13px;
}

.pager-input {
  width: 66px;
}

@media (max-width: 640px) {
  .pager-bar {
    flex-direction: column;
    align-items: stretch;
  }

  .pager-controls {
    justify-content: flex-start;
  }
}
</style>
