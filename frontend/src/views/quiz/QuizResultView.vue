<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Check, Copy, Home, Play, Trophy } from '@lucide/vue'
import { fetchProfile } from '../../api/auth'
import { fetchQuizResult, startQuiz } from '../../api/quiz'
import SessionReviewList from '../../components/SessionReviewList.vue'
import SkeletonBlock from '../../components/ui/SkeletonBlock.vue'
import { sessionState, setUser } from '../../store/session'
import { toast } from '../../store/toast'
import { formatDateTime, formatDelta, formatScore } from '../../utils/format'
import { getJudgmentTile, getRatingBand } from '../../utils/tier'

const route = useRoute()
const router = useRouter()

const sessionId = computed(() => route.params.id)
const result = ref(null)
const loading = ref(true)
const startingNext = ref(false)
const copied = ref(false)
const errorMessage = ref('')

const summary = computed(() => result.value?.summary || null)
const itemResults = computed(() => result.value?.itemResults || [])

const correctCount = computed(() => itemResults.value.filter((item) => item.isCorrect).length)
const answeredCount = computed(() => summary.value?.answeredItems ?? itemResults.value.length)
const accuracyText = computed(() => {
  if (!answeredCount.value) return '–'
  return `${Math.round((correctCount.value / answeredCount.value) * 100)}%`
})

const shareTiles = computed(() => {
  const total = Number(summary.value?.totalItems) || Math.max(20, itemResults.value.length)
  const byNo = new Map()
  for (const item of itemResults.value) {
    byNo.set(Number(item.itemNo), item)
  }
  const tiles = []
  for (let i = 1; i <= total; i += 1) {
    const item = byNo.get(i)
    if (!item || !item.answer) {
      tiles.push('empty')
    } else {
      tiles.push(getJudgmentTile(item))
    }
  }
  return tiles
})

const ratingBand = computed(() =>
  getRatingBand(summary.value?.ratingAfter ?? sessionState.user?.rating ?? 0),
)

const deltaClass = computed(() => {
  const d = Number(summary.value?.ratingDelta)
  if (Number.isNaN(d) || d === 0) return ''
  return d > 0 ? 'delta-pos' : 'delta-neg'
})

async function loadResult() {
  loading.value = true
  errorMessage.value = ''
  try {
    result.value = await fetchQuizResult(sessionId.value)
    await syncLatestProfile()
  } catch (error) {
    errorMessage.value = error?.message || '加载本场战报失败'
  } finally {
    loading.value = false
  }
}

async function syncLatestProfile() {
  if (!sessionState.user) return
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

async function handleCopyShare() {
  const glyph = (t) => (t === 'green' ? '🟩' : t === 'yellow' ? '🟨' : t === 'gray' ? '⬛' : '⬜')
  const rows = []
  for (let i = 0; i < shareTiles.value.length; i += 10) {
    rows.push(shareTiles.value.slice(i, i + 10).map(glyph).join(''))
  }
  const deltaStr = formatDelta(summary.value?.ratingDelta)
  const text = [
    `线性代数 No. ${sessionId.value} · ${correctCount.value}/${answeredCount.value} (${accuracyText.value})`,
    `展示总分 ${formatScore(summary.value?.rawTotalScore)} · Rating ${formatScore(summary.value?.ratingAfter)} (${deltaStr})`,
    ...rows,
  ].join('\n')

  try {
    await navigator.clipboard.writeText(text)
    copied.value = true
    toast.success('文字战报已复制到剪贴板')
    setTimeout(() => {
      copied.value = false
    }, 1800)
  } catch {
    toast.error('当前浏览器不支持自动复制，请手动截图分享')
  }
}

async function handleStartAnother() {
  if (startingNext.value) return
  startingNext.value = true
  try {
    const data = await startQuiz()
    router.push(`/quiz/session/${data.sessionId}`)
  } catch (error) {
    toast.error(error?.message || '开始新场次失败')
  } finally {
    startingNext.value = false
  }
}

watch(sessionId, loadResult)
onMounted(loadResult)
</script>

<template>
  <div class="page-stack">
    <div class="result-header">
      <div>
        <h2 class="page-heading">本场战报</h2>
        <p v-if="summary" class="caption-text tabular-nums" style="margin-top: 6px">
          {{ formatDateTime(summary.startedAt) }} — {{ formatDateTime(summary.finishedAt) }} ·
          {{ summary.finishType === 'EARLY_EXIT' ? '提前结算' : '完整完成' }}
        </p>
      </div>
      <span class="font-slab result-issue">No. {{ sessionId }}</span>
    </div>

    <div v-if="errorMessage" class="notice-strip error" role="alert">{{ errorMessage }}</div>

    <SkeletonBlock v-if="loading" :rows="5" height="22px" />

    <template v-else-if="summary">
      <!-- Stats Quartet -->
      <section class="stats-quartet" aria-label="本场核心数据">
        <div class="stat-cell">
          <div class="stat-num">{{ formatScore(summary.rawTotalScore) }}</div>
          <div class="stat-label">展示总分</div>
        </div>
        <div class="stat-cell">
          <div class="stat-num" :class="deltaClass">{{ formatDelta(summary.ratingDelta) }}</div>
          <div class="stat-label">Rating 变化</div>
        </div>
        <div class="stat-cell">
          <div class="stat-num">{{ accuracyText }}</div>
          <div class="stat-label">正确率 ({{ correctCount }}/{{ answeredCount }})</div>
        </div>
        <div class="stat-cell">
          <div class="stat-num">{{ formatScore(summary.ratingAfter) }}</div>
          <div class="stat-label">赛后 Rating</div>
        </div>
      </section>

      <!-- Signature Editorial Share Grid Card -->
      <section class="field-box share-card">
        <div class="share-head">
          <div class="font-slab share-title">Linear Algebra No. {{ sessionId }}</div>
          <div class="caption-text tabular-nums">
            Rating {{ formatScore(summary.ratingBefore) }} → {{ formatScore(summary.ratingAfter) }}
            · 内部做题分 {{ formatScore(summary.internalScore) }}
          </div>
          <span class="band share-band" :class="ratingBand.bandClass">{{ ratingBand.name }}</span>
        </div>

        <div class="share-grid" aria-label="本场作答方格阵">
          <span
            v-for="(tone, idx) in shareTiles"
            :key="idx"
            class="tile share-tile"
            :class="`tile-${tone}`"
          ></span>
        </div>

        <div class="legend-row" style="justify-content: center">
          <span class="legend-item"><span class="tile tile-green legend-dot"></span>满分答对</span>
          <span class="legend-item"><span class="tile tile-yellow legend-dot"></span>衰减答对</span>
          <span class="legend-item"><span class="tile tile-gray legend-dot"></span>答错</span>
          <span class="legend-item"><span class="tile tile-empty legend-dot"></span>未答</span>
        </div>

        <div class="action-row" style="justify-content: center">
          <button type="button" class="pill-btn sm pill-outline" @click="handleCopyShare">
            <Check v-if="copied" class="icon-xs" />
            <Copy v-else class="icon-xs" />
            <span>{{ copied ? '已复制战报' : '复制文字战报' }}</span>
          </button>
          <button type="button" class="pill-btn sm pill-primary" :disabled="startingNext" @click="handleStartAnother">
            <Play class="icon-xs" />
            <span>{{ startingNext ? '创建中...' : '再来一场' }}</span>
          </button>
          <button type="button" class="pill-btn sm pill-subtle" @click="router.push('/leaderboard')">
            <Trophy class="icon-xs" />
            <span>查看排行榜</span>
          </button>
          <button type="button" class="pill-btn sm pill-subtle" @click="router.push('/student/home')">
            <Home class="icon-xs" />
            <span>返回首页</span>
          </button>
        </div>
      </section>

      <!-- Reusable Question-by-Question Review -->
      <SessionReviewList :items="itemResults" answer-label="你的答案" />
    </template>
  </div>
</template>

<style scoped>
.result-header {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  padding-bottom: 12px;
  border-bottom: 1px solid var(--rule);
}

.result-issue {
  font-size: 16px;
  font-weight: 700;
  color: var(--ink);
}

.share-card {
  display: grid;
  justify-items: center;
  gap: 18px;
  text-align: center;
  padding: 28px 20px;
}

.share-head {
  display: grid;
  justify-items: center;
  gap: 6px;
}

.share-title {
  font-size: 20px;
  font-weight: 700;
  color: var(--ink);
}

.share-band {
  padding: 3px 12px;
  font-size: 12px;
  font-weight: 800;
}

.share-grid {
  display: inline-grid;
  grid-template-columns: repeat(10, auto);
  gap: 5px;
}

.share-tile {
  width: 22px;
  height: 22px;
}

@media (max-width: 480px) {
  .share-tile {
    width: 18px;
    height: 18px;
  }
}
</style>
