<script setup>
import { computed, nextTick, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { CheckCircle2, Flag, XCircle } from '@lucide/vue'
import { fetchProfile } from '../../api/auth'
import { fetchQuizResult } from '../../api/quiz'
import MatrixMark from '../../components/MatrixMark.vue'
import RatingDial from '../../components/RatingDial.vue'
import StatCard from '../../components/StatCard.vue'
import { sessionState, setUser } from '../../store/session'
import { formatDateTime, formatScore } from '../../utils/format'
import { bindQuestionImageFallback } from '../../utils/imageFallback'
import { sanitizeHtml } from '../../utils/sanitizeHtml'

const route = useRoute()
const result = ref(null)
const errorMessage = ref('')
const summary = computed(() => result.value?.summary || null)
const resultRef = ref(null)

async function loadResult() {
  errorMessage.value = ''
  try {
    result.value = await fetchQuizResult(route.params.id)
    await nextTick()
    bindQuestionImageFallback(resultRef.value)
    await syncLatestProfile()
  } catch (error) {
    errorMessage.value = error.message || '加载结果失败'
  }
}

async function syncLatestProfile() {
  if (!sessionState.user) {
    return
  }
  const ratingAfter = result.value?.summary?.ratingAfter
  if (ratingAfter !== null && ratingAfter !== undefined) {
    setUser({ ...sessionState.user, rating: ratingAfter })
  }
  try {
    const latestProfile = await fetchProfile()
    setUser({ ...sessionState.user, ...latestProfile })
  } catch (error) {
    console.warn(error)
  }
}

function correctAnswerKeys(item) {
  return (item?.correctAnswers || []).map((value) => String(value))
}

function isCorrectOption(item, option) {
  return correctAnswerKeys(item).includes(String(option.optionKey))
}

function isSelectedOption(item, option) {
  return String(item?.answer || '') === String(option.optionKey)
}

function resultOptionClass(item, option) {
  return {
    correct: isCorrectOption(item, option),
    wrong: isSelectedOption(item, option) && !isCorrectOption(item, option),
    selected: isSelectedOption(item, option),
  }
}

onMounted(loadResult)
</script>

<template>
  <div ref="resultRef" class="content-grid">
    <div class="panel surface dashboard-hero">
      <div class="dashboard-hero-grid">
        <div>
          <div class="brand-tag">场次结果</div>
          <div class="page-title">本场结果</div>
          <div class="subtle">展示分记录本场表现，Rating 变化进入排行榜。</div>
          <div v-if="summary" class="rank-cards">
            <div class="rank-card">
              <div class="panel-title">作答</div>
              <strong>{{ summary.answeredItems }} / {{ summary.totalItems }}</strong>
            </div>
            <div class="rank-card">
              <div class="panel-title">状态</div>
              <strong>{{ summary.finishType === 'EARLY_EXIT' ? '提前结束' : '完整完成' }}</strong>
            </div>
          </div>
        </div>
        <RatingDial
          :rating="summary?.ratingAfter ?? sessionState.user?.rating ?? 0"
          :delta="summary?.ratingDelta"
          label="赛后 Rating"
        />
      </div>
    </div>

    <div class="panel surface">
      <div class="stats-grid">
        <StatCard title="展示总分" :value="formatScore(result?.summary?.rawTotalScore)" hint="已作答题目累计展示得分" />
        <StatCard title="内部做题分" :value="formatScore(result?.summary?.internalScore)" hint="难度与期望表现" />
        <StatCard title="Rating 变化" :value="formatScore(result?.summary?.ratingDelta)" hint="长期评分变化" />
      </div>
    </div>

    <div class="panel surface" v-if="result?.summary">
      <div class="panel-title">
        <Flag class="icon-sm" />
        场次摘要
      </div>
      <div class="inline-meta" style="margin-top: 12px">
        <span>开始时间 {{ formatDateTime(result.summary.startedAt) }}</span>
        <span>结束时间 {{ formatDateTime(result.summary.finishedAt) }}</span>
        <span>作答 {{ result.summary.answeredItems }} / {{ result.summary.totalItems }}</span>
        <span>{{ result.summary.finishType === 'EARLY_EXIT' ? '提前结束' : '完整完成' }}</span>
        <span>状态 {{ result.summary.status }}</span>
      </div>
    </div>

    <div class="panel surface">
      <div class="panel-title">逐题明细</div>
      <div class="row-grid" style="margin-top: 16px">
        <div v-for="item in result?.itemResults || []" :key="item.itemNo" class="surface panel">
          <div class="inline-meta">
            <MatrixMark :label="item.question.chapterCode" :value="item.itemNo" tone="paper" />
            <span>第 {{ item.itemNo }} 题</span>
            <span>章节 {{ item.question.chapterCode }}</span>
            <span>期望正确率 {{ item.expectedProbability }}</span>
            <span :class="item.answer ? (item.isCorrect ? 'text-success' : 'text-danger') : ''">
              <CheckCircle2 v-if="item.answer && item.isCorrect" class="icon-sm" />
              <XCircle v-else-if="item.answer" class="icon-sm" />
              {{ item.answer ? (item.isCorrect ? '正确' : '错误') : '未作答' }}
            </span>
          </div>
          <div class="question-html result-stem" v-html="sanitizeHtml(item.question?.stem || '')"></div>
          <div v-if="item.question?.questionType === 'CHOICE'" class="choice-grid result-choice-grid">
            <div
              v-for="option in item.question.options || []"
              :key="option.optionKey"
              class="choice-option result-choice-option"
              :class="resultOptionClass(item, option)"
            >
              <strong>{{ option.optionKey }}.</strong>
              <span class="question-html option-html" v-html="sanitizeHtml(option.optionText || '')"></span>
            </div>
          </div>
          <div class="answer-summary">
            <span>你的答案：{{ item.answer || '-' }}</span>
            <span :class="item.answer ? (item.isCorrect ? 'text-success' : 'text-danger') : ''">
              结果：{{ item.answer ? (item.isCorrect ? '正确' : '错误') : '未作答' }}
            </span>
            <span>正确答案：{{ correctAnswerKeys(item).join('；') || '-' }}</span>
            <span>用时 {{ item.usedSeconds ?? '-' }} 秒</span>
            <span>单题分 {{ item.rawScore ?? '-' }}</span>
          </div>
        </div>
      </div>
    </div>

    <div v-if="errorMessage" class="message-bar error">{{ errorMessage }}</div>
  </div>
</template>
