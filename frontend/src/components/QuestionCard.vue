<script setup>
import { computed, nextTick, ref, watch } from 'vue'
import { CheckCircle2, XCircle } from '@lucide/vue'
import { sanitizeHtml } from '../utils/sanitizeHtml'
import { bindQuestionImageFallback } from '../utils/imageFallback'
import MatrixMark from './MatrixMark.vue'

const props = defineProps({
  question: {
    type: Object,
    default: null,
  },
  modelValue: {
    type: String,
    default: '',
  },
  secondsElapsed: {
    type: Number,
    default: 0,
  },
  feedback: {
    type: Object,
    default: null,
  },
  disabled: {
    type: Boolean,
    default: false,
  },
})

const emit = defineEmits(['update:modelValue'])
const cardRef = ref(null)

const sanitizedStem = computed(() => sanitizeHtml(props.question?.stem || ''))
const sanitizedOptions = computed(() =>
  (props.question?.options || []).map((option) => ({
    ...option,
    safeText: sanitizeHtml(option.optionText || ''),
  })),
)
const correctAnswerKeys = computed(() => (props.feedback?.correctAnswers || []).map((value) => String(value)))
const correctChoiceOptions = computed(() => {
  if (props.question?.questionType !== 'CHOICE') {
    return []
  }
  return sanitizedOptions.value.filter((option) => correctAnswerKeys.value.includes(String(option.optionKey)))
})
const correctAnswerText = computed(() => correctAnswerKeys.value.join('；'))

function selectChoice(value) {
  if (props.disabled) {
    return
  }
  emit('update:modelValue', value)
}

function refreshImageFallback() {
  nextTick(() => bindQuestionImageFallback(cardRef.value))
}

watch(() => props.question, refreshImageFallback, { immediate: true })
watch(() => props.feedback, refreshImageFallback)
</script>

<template>
  <div v-if="question" ref="cardRef" class="surface panel question-card">
    <div
      v-if="feedback"
      class="answer-feedback"
      :class="feedback.isCorrect ? 'success' : 'error'"
    >
      <div class="answer-feedback-title">
        <CheckCircle2 v-if="feedback.isCorrect" class="icon-sm" />
        <XCircle v-else class="icon-sm" />
        {{ feedback.isCorrect ? '回答正确' : '回答错误' }}
      </div>
      <div class="inline-meta">
        <span>本题得分 {{ feedback.rawScore }}</span>
        <span>时间分 {{ feedback.timeScore }}</span>
        <span>用时 {{ feedback.usedSeconds }} 秒</span>
      </div>
      <div class="correct-answer">
        <span class="correct-answer-label">正确答案</span>
        <div v-if="question.questionType === 'CHOICE'" class="correct-choice-list">
          <div v-for="option in correctChoiceOptions" :key="option.optionKey" class="correct-choice">
            <strong>{{ option.optionKey }}.</strong>
            <span class="question-html option-html" v-html="option.safeText"></span>
          </div>
        </div>
        <span v-else>{{ correctAnswerText || '-' }}</span>
      </div>
    </div>

    <div class="question-head">
      <div>
        <div class="button-row" style="width: auto">
          <MatrixMark :label="question.chapterCode" :value="question.difficultyLevel" tone="paper" />
          <div>
            <div class="pill brand">
              {{ question.questionType === 'CHOICE' ? '选择题' : '填空题' }}
            </div>
            <div class="inline-meta" style="margin-top: 8px">
              <span>章节 {{ question.chapterCode }}</span>
              <span>难度 {{ question.difficultyLevel }}</span>
            </div>
          </div>
        </div>
        <div class="question-html question-stem" v-html="sanitizedStem"></div>
      </div>
    </div>

    <div v-if="question.questionType === 'CHOICE'" class="choice-grid">
      <button
        v-for="option in sanitizedOptions"
        :key="option.optionKey"
        class="choice-option"
        :class="{ active: modelValue === option.optionKey }"
        :disabled="disabled"
        @click="selectChoice(option.optionKey)"
      >
        <strong>{{ option.optionKey }}.</strong>
        <span class="question-html option-html" v-html="option.safeText"></span>
      </button>
    </div>

    <div v-else class="field">
      <label>填入你的答案</label>
      <input
        :value="modelValue"
        :disabled="disabled"
        placeholder="例如 1、[1,0]、[[1,0],[0,1]]"
        @input="emit('update:modelValue', $event.target.value)"
      />
    </div>
  </div>
</template>
