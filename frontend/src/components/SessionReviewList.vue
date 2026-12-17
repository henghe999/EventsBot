<script setup>
import { computed, nextTick, ref, watch } from 'vue'
import { bindQuestionImageFallback } from '../utils/imageFallback'
import { sanitizeHtml } from '../utils/sanitizeHtml'
import { getChapterMeta, getJudgmentTile } from '../utils/tier'
import { formatScore } from '../utils/format'
import EmptyState from './ui/EmptyState.vue'

const props = defineProps({
  items: {
    type: Array,
    default: () => [],
  },
  answerLabel: {
    type: String,
    default: '你的答案',
  },
  showExpected: {
    type: Boolean,
    default: true,
  },
})

const filterMode = ref('all')
const listRef = ref(null)

const wrongCount = computed(() => (props.items || []).filter((item) => item.answer && !item.isCorrect).length)

const visibleItems = computed(() => {
  const all = props.items || []
  if (filterMode.value === 'wrong') {
    return all.filter((item) => item.answer && !item.isCorrect)
  }
  return all
})

function correctAnswerKeys(item) {
  return (item?.correctAnswers || []).map((val) => String(val))
}

function isCorrectOption(item, option) {
  return correctAnswerKeys(item).includes(String(option.optionKey))
}

function isSelectedOption(item, option) {
  return String(item?.answer || '') === String(option.optionKey)
}

function optionClass(item, option) {
  const right = isCorrectOption(item, option)
  const picked = isSelectedOption(item, option)
  return {
    'opt-right': right,
    'opt-wrong': picked && !right,
  }
}

function itemTileClass(item) {
  if (!item?.answer) {
    return 'tile-empty'
  }
  return `tile-${getJudgmentTile(item)}`
}

function refreshImages() {
  nextTick(() => bindQuestionImageFallback(listRef.value))
}

watch(visibleItems, refreshImages, { immediate: true })
</script>

<template>
  <section ref="listRef" class="section-block">
    <div class="section-head">
      <h2 class="section-title">逐题明细</h2>
      <div class="segment-tabs">
        <button
          type="button"
          class="segment-tab"
          :class="{ active: filterMode === 'all' }"
          @click="filterMode = 'all'"
        >
          全部 ({{ items.length }})
        </button>
        <button
          type="button"
          class="segment-tab"
          :class="{ active: filterMode === 'wrong' }"
          @click="filterMode = 'wrong'"
        >
          仅看错题 ({{ wrongCount }})
        </button>
      </div>
    </div>

    <div v-if="visibleItems.length" class="hairline-list">
      <article v-for="item in visibleItems" :key="item.itemNo" class="review-item">
        <div class="review-head">
          <div class="review-meta-left">
            <span class="tile font-slab review-tile" :class="itemTileClass(item)">
              {{ String(item.itemNo).padStart(2, '0') }}
            </span>
            <span class="band review-band" :class="getChapterMeta(item.question?.chapterCode).bandClass">
              {{ getChapterMeta(item.question?.chapterCode).name }} · {{ item.question?.chapterCode }}
            </span>
          </div>
          <div class="review-meta-right tabular-nums">
            <span v-if="showExpected && item.expectedProbability !== undefined">
              期望正确率 {{ Math.round(Number(item.expectedProbability) * 100) }}%
            </span>
            <span>用时 {{ item.usedSeconds ?? '–' }}s</span>
            <span>得分 {{ formatScore(item.rawScore) }}</span>
          </div>
        </div>

        <div class="question-html review-stem" v-html="sanitizeHtml(item.question?.stem || '')"></div>

        <div v-if="item.question?.questionType === 'CHOICE'" class="review-options">
          <div
            v-for="option in item.question.options || []"
            :key="option.optionKey"
            class="review-option"
            :class="optionClass(item, option)"
          >
            <strong class="font-slab">{{ option.optionKey }}.</strong>
            <span class="question-html" v-html="sanitizeHtml(option.optionText || '')"></span>
          </div>
        </div>

        <div class="review-footer">
          <span>{{ answerLabel }}：<strong>{{ item.answer || '未作答' }}</strong></span>
          <span>正确答案：<strong>{{ correctAnswerKeys(item).join('；') || '–' }}</strong></span>
          <span>
            判定：
            <strong :class="item.answer ? (item.isCorrect ? 'delta-pos' : 'delta-neg') : ''">
              {{ item.answer ? (item.isCorrect ? '正确' : '错误') : '未作答' }}
            </strong>
          </span>
        </div>
      </article>
    </div>

    <EmptyState
      v-else
      :title="filterMode === 'wrong' ? '本场没有错题' : '暂无题目明细'"
      :description="filterMode === 'wrong' ? '全对通关，可切回「全部」回顾解题用时。' : ''"
    />
  </section>
</template>

<style scoped>
.review-item {
  padding: 18px 0;
  border-bottom: 1px solid var(--rule);
  display: grid;
  gap: 12px;
  min-width: 0;
}

.review-item:last-child {
  border-bottom: 0;
}

.review-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  flex-wrap: wrap;
}

.review-meta-left,
.review-meta-right {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.review-meta-right {
  font-size: 12px;
  color: var(--ink-2);
  font-weight: 600;
}

.review-tile {
  width: 26px;
  height: 26px;
  font-size: 12px;
}

.review-band {
  padding: 3px 10px;
  font-size: 12px;
  font-weight: 800;
}

.review-stem {
  font-size: 15px;
  font-weight: 700;
}

.review-options {
  display: grid;
  gap: 8px;
}

.review-option {
  display: grid;
  grid-template-columns: 26px minmax(0, 1fr);
  gap: 8px;
  padding: 10px 12px;
  border-radius: var(--radius-key);
  border: 1px solid var(--rule);
  background: var(--paper);
  font-size: 14px;
}

.review-option.opt-right {
  border-color: var(--tile-green);
  background: var(--success-bg);
}

.review-option.opt-wrong {
  border-color: var(--tile-gray);
  background: var(--paper-subtle);
  color: var(--ink-2);
}

.review-footer {
  display: flex;
  align-items: center;
  gap: 16px;
  flex-wrap: wrap;
  font-size: 13px;
  color: var(--ink-2);
  padding-top: 4px;
}

.review-footer strong {
  color: var(--ink);
}
</style>
