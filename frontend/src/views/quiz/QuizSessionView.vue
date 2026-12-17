<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ArrowLeft, ArrowRight, Clock3, LogOut, Send } from '@lucide/vue'
import { fetchCurrentQuestion, finishQuizSession, submitAnswer } from '../../api/quiz'
import QuestionCard from '../../components/QuestionCard.vue'
import BaseModal from '../../components/ui/BaseModal.vue'
import SkeletonBlock from '../../components/ui/SkeletonBlock.vue'
import { toast } from '../../store/toast'
import { formatScore } from '../../utils/format'
import { bindQuestionImageFallback } from '../../utils/imageFallback'
import { sanitizeHtml } from '../../utils/sanitizeHtml'
import { getJudgmentTile } from '../../utils/tier'

const route = useRoute()
const router = useRouter()

const sessionId = computed(() => route.params.id)
const current = ref(null)
const progress = ref(null)
const tileMap = ref({})
const flippedItemNo = ref(null)
const answer = ref('')
const feedback = ref(null)
const initialLoading = ref(true)
const submitting = ref(false)
const advancing = ref(false)
const finishing = ref(false)
const exitModalOpen = ref(false)
const errorMessage = ref('')
const feedbackRef = ref(null)

// Drift-free timer anchored to server elapsedSeconds at load time
const secondsElapsed = ref(0)
let clockBaseSeconds = 0
let clockOriginMs = 0
let timerHandle = null

const totalItems = computed(() => Number(progress.value?.totalItems) || 20)
const answeredItems = computed(() => Number(progress.value?.answeredItems) || 0)
const fullTimeSeconds = computed(() => Number(progress.value?.fullTimeSeconds) || 60)
const zeroTimeSeconds = computed(() => Number(progress.value?.zeroTimeSeconds) || 240)

const timeScorePreview = computed(() => {
  const t = secondsElapsed.value
  const full = fullTimeSeconds.value
  const zero = zeroTimeSeconds.value
  if (t <= full) return 25
  if (t <= zero && zero > full) {
    return Math.max(0, Math.round((25 * (zero - t)) / (zero - full)))
  }
  return 0
})

const timeTileClass = computed(() => {
  if (secondsElapsed.value <= fullTimeSeconds.value) return 'tile-green'
  if (secondsElapsed.value <= zeroTimeSeconds.value) return 'tile-yellow'
  return 'tile-gray'
})

const timeStatusText = computed(() => {
  if (secondsElapsed.value <= fullTimeSeconds.value) return '满时间分'
  if (secondsElapsed.value <= zeroTimeSeconds.value) return '衰减中'
  return '仅计基础分'
})

const boardCells = computed(() => {
  const count = totalItems.value
  const currentNo = Number(current.value?.itemNo) || 0
  const cells = []
  for (let i = 1; i <= count; i += 1) {
    let tone = tileMap.value[i]
    if (!tone) {
      tone = i === currentNo ? 'current' : 'empty'
    }
    cells.push({
      itemNo: i,
      tone,
      flipped: flippedItemNo.value === i,
    })
  }
  return cells
})

const correctAnswerKeys = computed(() =>
  (feedback.value?.correctAnswers || []).map((val) => String(val)),
)

const correctChoiceOptions = computed(() => {
  if (current.value?.question?.questionType !== 'CHOICE') {
    return []
  }
  return (current.value?.question?.options || [])
    .filter((opt) => correctAnswerKeys.value.includes(String(opt.optionKey)))
    .map((opt) => ({
      ...opt,
      safeText: sanitizeHtml(opt.optionText || ''),
    }))
})

const feedbackTileClass = computed(() => {
  if (!feedback.value) return 'tile-empty'
  return `tile-${getJudgmentTile(feedback.value, fullTimeSeconds.value)}`
})

function startTimer(initialSeconds = 0) {
  stopTimer()
  clockBaseSeconds = Math.max(0, Number(initialSeconds) || 0)
  clockOriginMs = Date.now()
  secondsElapsed.value = clockBaseSeconds
  timerHandle = setInterval(() => {
    secondsElapsed.value = clockBaseSeconds + Math.floor((Date.now() - clockOriginMs) / 1000)
  }, 500)
}

function stopTimer() {
  if (timerHandle) {
    clearInterval(timerHandle)
    timerHandle = null
  }
}

function syncTileMapFromSummary(summaryList, fullSec) {
  const nextMap = { ...tileMap.value }
  for (const item of summaryList || []) {
    nextMap[Number(item.itemNo)] = getJudgmentTile(item, fullSec)
  }
  tileMap.value = nextMap
}

async function loadCurrent() {
  if (!sessionId.value) return
  errorMessage.value = ''
  try {
    const data = await fetchCurrentQuestion(sessionId.value)
    if (data?.summary?.status === 'COMPLETED') {
      stopTimer()
      router.replace(`/quiz/result/${sessionId.value}`)
      return
    }
    current.value = {
      sessionId: data.sessionId,
      itemNo: data.itemNo,
      question: data.question,
    }
    progress.value = data.progress || {
      sessionId: data.sessionId,
      itemNo: data.itemNo,
      answeredItems: Math.max(0, (Number(data.itemNo) || 1) - 1),
      totalItems: 20,
      fullTimeSeconds: 60,
      zeroTimeSeconds: 240,
    }
    syncTileMapFromSummary(data.answeredSummary, Number(progress.value.fullTimeSeconds) || 60)
    answer.value = ''
    feedback.value = null
    flippedItemNo.value = null
    startTimer(data.elapsedSeconds ?? data.progress?.elapsedSeconds ?? 0)
  } catch (error) {
    errorMessage.value = error?.message || '加载当前题目失败'
  } finally {
    initialLoading.value = false
  }
}

async function handleSubmit() {
  if (submitting.value || finishing.value || feedback.value || !current.value) {
    return
  }
  if (!String(answer.value || '').trim()) {
    errorMessage.value = '请先选择选项或填写答案'
    return
  }
  submitting.value = true
  errorMessage.value = ''
  try {
    const data = await submitAnswer(sessionId.value, {
      itemNo: current.value.itemNo,
      answer: String(answer.value).trim(),
      clientSubmitAt: new Date().toISOString(),
      deferNextQuestion: true,
    })
    // Stop timer immediately — next question will NOT start timing until user clicks Next
    stopTimer()
    feedback.value = data

    const itemNo = Number(current.value.itemNo)
    tileMap.value = {
      ...tileMap.value,
      [itemNo]: getJudgmentTile(data, fullTimeSeconds.value),
    }
    flippedItemNo.value = itemNo

    if (progress.value) {
      progress.value = {
        ...progress.value,
        answeredItems: data.answeredItems ?? answeredItems.value + 1,
        totalItems: data.totalItems ?? totalItems.value,
      }
    }

    await nextTick()
    bindQuestionImageFallback(feedbackRef.value)
  } catch (error) {
    errorMessage.value = error?.message || '提交答案失败'
  } finally {
    submitting.value = false
  }
}

async function handleAdvance() {
  if (advancing.value || !feedback.value) return
  if (feedback.value.result || !feedback.value.hasNextQuestion) {
    stopTimer()
    router.replace(`/quiz/result/${sessionId.value}`)
    return
  }
  advancing.value = true
  errorMessage.value = ''
  try {
    await loadCurrent()
  } finally {
    advancing.value = false
  }
}

function openExitModal() {
  if (submitting.value || finishing.value || advancing.value) return
  exitModalOpen.value = true
}

async function confirmFinishEarly() {
  if (finishing.value) return
  finishing.value = true
  errorMessage.value = ''
  try {
    await finishQuizSession(sessionId.value)
    stopTimer()
    exitModalOpen.value = false
    toast.info('已提前结算本场作答')
    router.replace(`/quiz/result/${sessionId.value}`)
  } catch (error) {
    exitModalOpen.value = false
    errorMessage.value = error?.message || '提前结束考试失败'
  } finally {
    finishing.value = false
  }
}

function leaveWithoutFinish() {
  stopTimer()
  exitModalOpen.value = false
  router.push('/student/home')
}

function handleKeydown(event) {
  if (exitModalOpen.value || initialLoading.value || submitting.value || advancing.value) {
    return
  }
  const tag = event.target?.tagName?.toLowerCase()
  const isTyping = tag === 'input' || tag === 'textarea' || tag === 'select'

  if (feedback.value) {
    if (event.key === 'Enter' && !isTyping) {
      event.preventDefault()
      handleAdvance()
    }
    return
  }

  if (isTyping || current.value?.question?.questionType !== 'CHOICE') {
    return
  }

  const options = current.value?.question?.options || []
  const key = event.key.toUpperCase()
  if (/^[1-9]$/.test(key)) {
    const idx = Number(key) - 1
    if (options[idx]) {
      answer.value = String(options[idx].optionKey)
      errorMessage.value = ''
    }
    return
  }
  const matched = options.find((opt) => String(opt.optionKey).toUpperCase() === key)
  if (matched) {
    answer.value = String(matched.optionKey)
    errorMessage.value = ''
    return
  }
  if (event.key === 'Enter' && String(answer.value || '').trim()) {
    event.preventDefault()
    handleSubmit()
  }
}

watch(
  sessionId,
  () => {
    tileMap.value = {}
    initialLoading.value = true
    loadCurrent()
  },
  { immediate: true },
)

onMounted(() => {
  window.addEventListener('keydown', handleKeydown)
})

onBeforeUnmount(() => {
  stopTimer()
  window.removeEventListener('keydown', handleKeydown)
})
</script>

<template>
  <div class="quiz-page">
    <!-- Focused Minimal Top Header -->
    <header class="quiz-topbar">
      <div class="quiz-topbar-inner">
        <button
          type="button"
          class="pill-btn sm pill-subtle"
          :disabled="submitting || finishing || advancing"
          @click="openExitModal"
        >
          <ArrowLeft class="icon-xs" />
          <span>退出考试</span>
        </button>

        <div class="quiz-issue font-slab">
          No. {{ sessionId }} · {{ String(current?.itemNo || 1).padStart(2, '0') }} / {{ totalItems }}
        </div>

        <div class="quiz-timer tabular-nums" :aria-label="`当前用时 ${secondsElapsed} 秒`">
          <span class="tile timer-dot" :class="feedback ? 'tile-empty' : timeTileClass"></span>
          <Clock3 class="icon-xs" />
          <span>{{ secondsElapsed }}s</span>
          <span class="timer-detail">
            <template v-if="feedback">· 已停表</template>
            <template v-else>· {{ timeStatusText }} +{{ timeScorePreview }}</template>
          </span>
        </div>
      </div>
    </header>

    <main class="quiz-main">
      <div class="quiz-container">
        <!-- 20-Tile Square Judgment Board -->
        <section class="board-section" aria-label="本场 20 题作答进度">
          <div class="tile-board">
            <span
              v-for="cell in boardCells"
              :key="cell.itemNo"
              class="tile font-slab board-tile"
              :class="[`tile-${cell.tone}`, { 'tile-flip': cell.flipped }]"
            >
              {{ cell.itemNo }}
            </span>
          </div>
          <div class="board-subrow">
            <div class="legend-row">
              <span class="legend-item"><span class="tile tile-green legend-dot"></span>满分答对</span>
              <span class="legend-item"><span class="tile tile-yellow legend-dot"></span>衰减答对</span>
              <span class="legend-item"><span class="tile tile-gray legend-dot"></span>答错</span>
            </div>
            <span class="caption-text tabular-nums">已完成 {{ answeredItems }} / {{ totalItems }}</span>
          </div>
        </section>

        <div v-if="errorMessage" class="notice-strip error" role="alert">{{ errorMessage }}</div>

        <SkeletonBlock v-if="initialLoading" :rows="5" height="24px" />

        <template v-else-if="current?.question">
          <QuestionCard
            v-model="answer"
            :question="current.question"
            :feedback="feedback"
            :disabled="Boolean(feedback) || submitting || finishing || advancing"
            @submit="handleSubmit"
          />

          <!-- Pre-Submit Command Bar -->
          <div v-if="!feedback" class="quiz-command">
            <span class="caption-text">
              答对得分 = 75 + 时间分（{{ fullTimeSeconds }}s 内满 25 分，{{ zeroTimeSeconds }}s 后归零）
            </span>
            <button
              type="button"
              class="pill-btn lg pill-primary"
              :disabled="submitting || finishing || !String(answer || '').trim()"
              @click="handleSubmit"
            >
              <Send class="icon-xs" />
              <span>{{ submitting ? '判题中...' : '提交答案' }}</span>
            </button>
          </div>

          <!-- Post-Submit Warm Gray Judgment Strip (Next question timer does NOT start until user clicks Next) -->
          <section v-else ref="feedbackRef" class="field-box feedback-strip" role="status">
            <div class="feedback-main">
              <span class="tile font-slab feedback-tile" :class="feedbackTileClass">
                {{ feedback.isCorrect ? '✓' : '✕' }}
              </span>
              <div class="feedback-copy">
                <div class="feedback-title">
                  {{ feedback.isCorrect ? '回答正确' : '回答错误' }}
                  <span class="font-slab feedback-score">· +{{ formatScore(feedback.rawScore) }} 分</span>
                </div>
                <div class="caption-text tabular-nums">
                  时间分 {{ formatScore(feedback.timeScore) }} · 用时 {{ feedback.usedSeconds }} 秒 · 下一题尚未开始计时
                </div>

                <div class="feedback-correct">
                  <span class="feedback-label">正确答案：</span>
                  <div v-if="current.question.questionType === 'CHOICE'" class="feedback-choices">
                    <div v-for="opt in correctChoiceOptions" :key="opt.optionKey" class="feedback-choice-row">
                      <strong class="font-slab">{{ opt.optionKey }}.</strong>
                      <span class="question-html" v-html="opt.safeText"></span>
                    </div>
                  </div>
                  <strong v-else>{{ correctAnswerKeys.join('；') || '–' }}</strong>
                </div>
              </div>
            </div>

            <div class="feedback-actions">
              <button
                type="button"
                class="pill-btn lg pill-primary"
                :disabled="advancing"
                @click="handleAdvance"
              >
                <span>
                  {{
                    advancing
                      ? '加载中...'
                      : feedback.result || !feedback.hasNextQuestion
                        ? '查看本场战报'
                        : '下一题'
                  }}
                </span>
                <ArrowRight class="icon-sm" />
              </button>
            </div>
          </section>
        </template>
      </div>
    </main>

    <!-- Custom Editorial Exit Modal (Replaces window.confirm) -->
    <BaseModal
      :open="exitModalOpen"
      :title="answeredItems > 0 ? '退出考试并结算本场？' : '暂离当前场次？'"
      :subtitle="`场次 No. ${sessionId} · 已完成 ${answeredItems} / ${totalItems} 题`"
      @close="exitModalOpen = false"
    >
      <p v-if="answeredItems > 0" class="muted-text">
        系统将按已提交的 <strong>{{ answeredItems }}</strong> 题结算本场成绩并更新 Rating，当前未提交的题目不会计分。若想稍后再回来继续，也可以直接返回首页。
      </p>
      <p v-else class="muted-text">
        至少完成 1 题后才能提前结算 Rating。你可以先返回首页，稍后从首页「继续做题」随时回到当前进度。
      </p>

      <template #footer>
        <button type="button" class="pill-btn sm pill-subtle" :disabled="finishing" @click="exitModalOpen = false">
          继续作答
        </button>
        <button type="button" class="pill-btn sm pill-outline" :disabled="finishing" @click="leaveWithoutFinish">
          暂回首页
        </button>
        <button
          v-if="answeredItems > 0"
          type="button"
          class="pill-btn sm pill-danger"
          :disabled="finishing"
          @click="confirmFinishEarly"
        >
          <LogOut class="icon-xs" />
          <span>{{ finishing ? '结算中...' : '提前结束并结算' }}</span>
        </button>
      </template>
    </BaseModal>
  </div>
</template>

<style scoped>
.quiz-page {
  min-height: 100vh;
  background: var(--paper);
  display: flex;
  flex-direction: column;
}

.quiz-topbar {
  position: sticky;
  top: 0;
  z-index: 40;
  background: var(--paper);
  border-bottom: 1.5px solid var(--ink);
}

.quiz-topbar-inner {
  max-width: var(--quiz-max);
  margin: 0 auto;
  padding: 0 20px;
  min-height: 58px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.quiz-issue {
  font-size: 15px;
  font-weight: 700;
  color: var(--ink);
  white-space: nowrap;
}

.quiz-timer {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  font-weight: 700;
  color: var(--ink);
  white-space: nowrap;
}

.timer-dot {
  width: 10px;
  height: 10px;
}

.quiz-main {
  flex: 1;
}

.quiz-container {
  max-width: var(--quiz-max);
  margin: 0 auto;
  padding: 24px 20px 48px;
  display: grid;
  gap: 22px;
}

.board-section {
  display: grid;
  gap: 8px;
}

.tile-board {
  display: grid;
  grid-template-columns: repeat(20, minmax(0, 1fr));
  gap: 4px;
}

.board-tile {
  height: 28px;
  font-size: 11px;
}

.board-subrow {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  flex-wrap: wrap;
}

.quiz-command {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  flex-wrap: wrap;
  padding-top: 16px;
  border-top: 1px solid var(--rule);
}

.feedback-strip {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 18px;
  flex-wrap: wrap;
  animation: subtle-rise 180ms ease-out;
}

.feedback-main {
  display: flex;
  align-items: flex-start;
  gap: 14px;
  flex: 1;
  min-width: 240px;
}

.feedback-tile {
  width: 36px;
  height: 36px;
  font-size: 18px;
}

.feedback-copy {
  display: grid;
  gap: 6px;
  min-width: 0;
  flex: 1;
}

.feedback-title {
  font-size: 16px;
  font-weight: 900;
  color: var(--ink);
}

.feedback-score {
  font-size: 15px;
  font-weight: 700;
}

.feedback-correct {
  margin-top: 4px;
  font-size: 14px;
  color: var(--ink);
  display: grid;
  gap: 4px;
}

.feedback-label {
  font-size: 12px;
  font-weight: 700;
  color: var(--ink-2);
}

.feedback-choices {
  display: grid;
  gap: 4px;
}

.feedback-choice-row {
  display: grid;
  grid-template-columns: 24px minmax(0, 1fr);
  gap: 6px;
  align-items: start;
}

.feedback-actions {
  display: flex;
  align-items: center;
  align-self: center;
}

@media (max-width: 720px) {
  .quiz-topbar-inner {
    padding: 0 14px;
    min-height: 54px;
  }

  .timer-detail {
    display: none;
  }

  .quiz-container {
    padding: 16px 14px 36px;
    gap: 18px;
  }

  .tile-board {
    grid-template-columns: repeat(10, minmax(0, 1fr));
  }

  .quiz-command {
    flex-direction: column;
    align-items: stretch;
  }

  .feedback-actions {
    width: 100%;
  }

  .feedback-actions > .pill-btn {
    width: 100%;
  }
}
</style>
