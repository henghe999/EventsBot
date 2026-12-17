<script setup>
import { computed, nextTick, ref, watch } from 'vue'
import { bindQuestionImageFallback } from '../utils/imageFallback'
import { sanitizeHtml } from '../utils/sanitizeHtml'
import { getChapterMeta } from '../utils/tier'
import { questionTypeLabel } from '../utils/format'

const props = defineProps({
  question: {
    type: Object,
    default: null,
  },
  modelValue: {
    type: String,
    default: '',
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

const emit = defineEmits(['update:modelValue', 'submit'])

const cardRef = ref(null)
const inputRef = ref(null)

const chapterMeta = computed(() => getChapterMeta(props.question?.chapterCode))
const sanitizedStem = computed(() => sanitizeHtml(props.question?.stem || ''))
const sanitizedOptions = computed(() =>
  (props.question?.options || []).map((option) => ({
    ...option,
    safeText: sanitizeHtml(option.optionText || ''),
  })),
)

const correctAnswerKeys = computed(() =>
  (props.feedback?.correctAnswers || []).map((val) => String(val)),
)

function optionStateClass(optionKey) {
  const key = String(optionKey)
  if (!props.feedback) {
    return { 'is-selected': String(props.modelValue) === key }
  }
  const isRight = correctAnswerKeys.value.includes(key)
  const isPicked = String(props.modelValue) === key
  return {
    'is-right': isRight,
    'is-wrong': isPicked && !isRight,
  }
}

function selectChoice(value) {
  if (props.disabled) {
    return
  }
  emit('update:modelValue', String(value))
}

function refreshImages() {
  nextTick(() => {
    bindQuestionImageFallback(cardRef.value)
    if (props.question?.questionType === 'BLANK' && !props.disabled) {
      inputRef.value?.focus()
    }
  })
}

watch(() => props.question, refreshImages, { immediate: true })
watch(() => props.feedback, refreshImages)
</script>

<template>
  <article v-if="question" ref="cardRef" class="question-stage">
    <!-- Connections-style Grouping Band (8px radius, dark ink, zero purple) -->
    <div class="band chapter-band" :class="chapterMeta.bandClass">
      <div class="band-left">
        <span class="band-chapter">{{ chapterMeta.name }}</span>
        <span class="font-slab band-code">{{ chapterMeta.code }}</span>
      </div>
      <div class="band-right">
        <span>{{ questionTypeLabel(question.questionType) }}</span>
        <span class="font-slab">Lv.{{ question.difficultyLevel ?? '-' }}</span>
      </div>
    </div>

    <!-- Clean Paper Stem (Preserves sanitized HTML & formula images) -->
    <div class="question-html stem-body" v-html="sanitizedStem"></div>

    <!-- Choice Options: 6px Keycap Buttons -->
    <div v-if="question.questionType === 'CHOICE'" class="choice-list" role="radiogroup" aria-label="题目选项">
      <button
        v-for="option in sanitizedOptions"
        :key="option.optionKey"
        type="button"
        class="choice-key"
        :class="optionStateClass(option.optionKey)"
        :disabled="disabled"
        :aria-pressed="String(modelValue) === String(option.optionKey)"
        @click="selectChoice(option.optionKey)"
      >
        <span class="choice-letter font-slab">{{ option.optionKey }}.</span>
        <span class="question-html choice-content" v-html="option.safeText"></span>
      </button>
    </div>

    <!-- Blank Question Input -->
    <div v-else class="blank-area">
      <label class="field-label" for="blank-answer-input">填写答案</label>
      <input
        id="blank-answer-input"
        ref="inputRef"
        :value="modelValue"
        :disabled="disabled"
        class="text-input blank-input"
        autocomplete="off"
        placeholder="例如：1、[1,0]、[[1,0],[0,1]]"
        @input="emit('update:modelValue', $event.target.value)"
        @keyup.enter="!disabled && emit('submit')"
      />
      <p class="caption-text">按 Enter 可直接提交答案，数值题支持后端预设容差判定。</p>
    </div>
  </article>
</template>

<style scoped>
.question-stage {
  display: grid;
  gap: 20px;
  min-width: 0;
}

.chapter-band {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 10px 16px;
  flex-wrap: wrap;
}

.band-left,
.band-right {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  font-size: 13px;
  font-weight: 800;
}

.band-code {
  font-size: 12px;
  opacity: 0.78;
}

.stem-body {
  font-size: clamp(17px, 2.2vw, 20px);
  font-weight: 700;
  line-height: 1.65;
  color: var(--ink);
  padding: 4px 0;
}

.choice-list {
  display: grid;
  gap: 10px;
}

.choice-key {
  width: 100%;
  display: grid;
  grid-template-columns: 32px minmax(0, 1fr);
  align-items: start;
  gap: 10px;
  padding: 14px 16px;
  border-radius: var(--radius-key);
  border: 1.5px solid var(--rule);
  background: var(--paper);
  text-align: left;
  color: var(--ink);
  min-height: 52px;
  transition: border-color 130ms ease, background-color 130ms ease;
}

.choice-key:hover:not(:disabled) {
  border-color: var(--ink);
  background: var(--paper-subtle);
}

.choice-key.is-selected {
  border: 2px solid var(--ink);
  background: var(--paper-subtle);
  padding: 13.5px 15.5px;
}

.choice-key.is-right {
  border: 2px solid var(--tile-green);
  background: var(--success-bg);
  opacity: 1;
}

.choice-key.is-wrong {
  border: 2px solid var(--tile-gray);
  background: var(--paper-subtle);
  color: var(--ink-2);
  opacity: 0.85;
}

.choice-key:disabled {
  opacity: 0.78;
}

.choice-key.is-right:disabled {
  opacity: 1;
}

.choice-letter {
  font-size: 15px;
  font-weight: 700;
  line-height: 1.6;
  color: var(--ink);
}

.choice-content {
  font-size: 15px;
  font-weight: 500;
  min-width: 0;
}

.blank-area {
  display: grid;
  gap: 8px;
}

.blank-input {
  min-height: 48px;
  font-size: 16px;
}
</style>
