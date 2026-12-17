<script setup>
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { LogOut, SendHorizonal } from '@lucide/vue'
import { fetchCurrentQuestion, finishQuizSession, submitAnswer } from '../../api/quiz'
import QuestionCard from '../../components/QuestionCard.vue'
import StatusStrip from '../../components/StatusStrip.vue'

const route = useRoute()
const router = useRouter()
const sessionId = route.params.id

const current = ref(null)
const progress = ref(null)
const answer = ref('')
const loading = ref(false)
const finishing = ref(false)
const feedback = ref(null)
const errorMessage = ref('')
const secondsElapsed = ref(0)
let timerHandle = null

function resetTimer(initialSeconds = 0) {
  secondsElapsed.value = Math.max(0, Number(initialSeconds) || 0)
  clearInterval(timerHandle)
  timerHandle = setInterval(() => {
    secondsElapsed.value += 1
  }, 1000)
}

async function loadCurrent() {
  errorMessage.value = ''
  try {
    const data = await fetchCurrentQuestion(sessionId)
    current.value = { sessionId: data.sessionId, itemNo: data.itemNo, question: data.question }
    progress.value = data.progress
    answer.value = ''
    resetTimer(data.elapsedSeconds ?? data.progress?.elapsedSeconds ?? 0)
  } catch (error) {
    errorMessage.value = error.message || '加载当前题目失败'
  }
}

async function handleSubmit() {
  if (!String(answer.value || '').trim()) {
    errorMessage.value = '请先填写答案或选择选项'
    return
  }
  loading.value = true
  errorMessage.value = ''
  try {
    const data = await submitAnswer(sessionId, {
      itemNo: current.value.itemNo,
      answer: answer.value,
      clientSubmitAt: new Date().toISOString(),
    })
    feedback.value = data
    if (data.result) {
      clearInterval(timerHandle)
      setTimeout(() => {
        router.replace(`/quiz/result/${sessionId}`)
      }, 800)
      return
    }
    if (data.nextQuestion) {
      setTimeout(() => {
        current.value = {
          sessionId: data.nextQuestion.sessionId,
          itemNo: data.nextQuestion.itemNo,
          question: data.nextQuestion.question,
        }
        progress.value = {
          sessionId: data.nextQuestion.sessionId,
          itemNo: data.nextQuestion.itemNo,
          answeredItems: data.nextQuestion.itemNo - 1,
          totalItems: progress.value?.totalItems || 20,
          elapsedSeconds: data.nextQuestion.elapsedSeconds || 0,
        }
        answer.value = ''
        feedback.value = null
        resetTimer(data.nextQuestion.elapsedSeconds || 0)
      }, 700)
    }
  } catch (error) {
    errorMessage.value = error.message || '提交失败'
  } finally {
    loading.value = false
  }
}

async function handleFinish() {
  const answeredItems = progress.value?.answeredItems || 0
  if (answeredItems <= 0) {
    errorMessage.value = '至少完成 1 题后才能退出考试并计算 rating'
    return
  }
  const confirmed = window.confirm(`确定退出考试并结束本场吗？系统将按已完成的 ${answeredItems} 题计算 rating，当前未提交的答案不会计分。`)
  if (!confirmed) {
    return
  }
  finishing.value = true
  errorMessage.value = ''
  try {
    await finishQuizSession(sessionId)
    clearInterval(timerHandle)
    router.replace(`/quiz/result/${sessionId}`)
  } catch (error) {
    errorMessage.value = error.message || '退出考试失败'
  } finally {
    finishing.value = false
  }
}

onMounted(loadCurrent)
onBeforeUnmount(() => clearInterval(timerHandle))
</script>

<template>
  <div class="content-grid">
    <div class="panel surface">
      <div class="panel-head">
        <div>
          <div class="brand-tag">答题场次</div>
          <div class="page-title">第 {{ current?.itemNo || '-' }} 题</div>
        </div>
      </div>
      <StatusStrip
        :item-no="current?.itemNo"
        :total-items="progress?.totalItems || 20"
        :answered-items="progress?.answeredItems || 0"
        :seconds-elapsed="secondsElapsed"
        :chapter-code="current?.question?.chapterCode"
        :difficulty-level="current?.question?.difficultyLevel"
      />
    </div>

    <QuestionCard
      :question="current?.question"
      v-model="answer"
      :seconds-elapsed="secondsElapsed"
      :feedback="feedback"
      :disabled="Boolean(feedback) || loading || finishing"
    />

    <div class="quiz-command">
      <div class="inline-meta">
        <span>答对得分 = 75 + 时间分</span>
        <span>60 秒内满时间分</span>
        <span>240 秒后时间分为 0</span>
      </div>
      <div class="button-row" style="width: auto">
      <button class="button-primary" :disabled="loading || finishing || Boolean(feedback)" @click="handleSubmit">
        <SendHorizonal class="icon-sm" />
        {{ loading ? '提交中...' : '提交答案' }}
      </button>
      <button class="button-danger" :disabled="loading || finishing" @click="handleFinish">
        <LogOut class="icon-sm" />
        {{ finishing ? '结束中...' : '退出考试' }}
      </button>
      </div>
    </div>

    <div v-if="errorMessage" class="message-bar error">{{ errorMessage }}</div>
  </div>
</template>
