<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { Play, Settings, Trophy } from '@lucide/vue'
import { fetchStudentHome } from '../../api/student'
import { fetchQuizSessions, startQuiz } from '../../api/quiz'
import MatrixMark from '../../components/MatrixMark.vue'
import RatingDial from '../../components/RatingDial.vue'
import StatCard from '../../components/StatCard.vue'
import { sessionState, setUser } from '../../store/session'
import { formatDateTime, formatScore } from '../../utils/format'

const router = useRouter()
const home = ref(null)
const history = ref({ records: [] })
const historyPage = ref({ pageNo: 1, pageSize: 5 })
const loading = ref(false)
const errorMessage = ref('')

const historyTotalPages = computed(() =>
  Math.max(1, Math.ceil((history.value.total || 0) / historyPage.value.pageSize)),
)
const historyCanPrev = computed(() => (history.value.records || []).length > 0 && historyPage.value.pageNo > 1)
const historyCanNext = computed(() => (history.value.records || []).length > 0 && historyPage.value.pageNo < historyTotalPages.value)
const latestRatingDelta = computed(() =>
  home.value?.recentSession?.rating_delta ?? home.value?.recentSession?.ratingDelta ?? null,
)

async function loadHome() {
  errorMessage.value = ''
  try {
    home.value = await fetchStudentHome()
    syncUserRatingFromHome()
    await loadHistory()
  } catch (error) {
    errorMessage.value = error.message || '加载首页失败'
  }
}

async function loadHistory() {
  history.value = await fetchQuizSessions({
    pageNo: historyPage.value.pageNo,
    pageSize: historyPage.value.pageSize,
  })
  if (history.value.total > 0 && historyPage.value.pageNo > historyTotalPages.value) {
    historyPage.value.pageNo = historyTotalPages.value
    await loadHistory()
  }
}

function syncUserRatingFromHome() {
  if (!sessionState.user || home.value?.rating === null || home.value?.rating === undefined) {
    return
  }
  setUser({ ...sessionState.user, rating: home.value.rating })
}

async function handleStartQuiz() {
  try {
    loading.value = true
    const data = await startQuiz()
    router.push(`/quiz/session/${data.sessionId}`)
  } catch (error) {
    errorMessage.value = error.message || '开始做题失败'
  } finally {
    loading.value = false
  }
}

function changeHistoryPage(pageNo) {
  const normalized = Math.min(Math.max(1, Number(pageNo) || 1), historyTotalPages.value)
  if (normalized === historyPage.value.pageNo) {
    return
  }
  historyPage.value.pageNo = normalized
  loadHistory()
}

function rowValue(row, camelKey, snakeKey) {
  return row?.[camelKey] ?? row?.[snakeKey]
}

function openSessionDetail(session) {
  if (session.status === 'IN_PROGRESS') {
    router.push(`/quiz/session/${session.id}`)
    return
  }
  router.push(`/quiz/result/${session.id}`)
}

onMounted(loadHome)
</script>

<template>
  <div class="content-grid">
    <div class="panel surface dashboard-hero">
      <div class="dashboard-hero-grid">
        <div>
          <div class="brand-tag">评级驾驶舱</div>
          <div class="page-title">{{ sessionState.user?.nickname || '同学' }}</div>
          <div class="subtle">20 题一场，难度会跟随你的表现实时调整。</div>
          <div class="rank-cards">
            <div class="rank-card">
              <div class="panel-title">全站排名</div>
              <strong>{{ home?.rankSummary?.globalRank || '-' }}</strong>
            </div>
            <div class="rank-card">
              <div class="panel-title">班级排名</div>
              <strong>{{ home?.rankSummary?.classRank || '-' }}</strong>
            </div>
          </div>
          <div class="button-row dashboard-hero-actions">
            <button class="button-primary" :disabled="loading" @click="handleStartQuiz">
              <Play class="icon-sm" />
              {{ loading ? '创建中...' : '开始做题' }}
            </button>
            <button class="button-secondary" @click="router.push('/leaderboard')">
              <Trophy class="icon-sm" />
              排行榜
            </button>
            <button class="button-ghost" @click="router.push('/student/settings')">
              <Settings class="icon-sm" />
              账户设置
            </button>
          </div>
        </div>
        <div>
          <RatingDial
            :rating="home?.rating ?? sessionState.user?.rating ?? 0"
            :rank="home?.rankSummary?.globalRank || '-'"
            :delta="latestRatingDelta"
          />
        </div>
      </div>
    </div>

    <div class="stats-grid">
      <StatCard title="当前 Rating" :value="formatScore(home?.rating ?? sessionState.user?.rating ?? 0)" hint="长期评分" />
      <StatCard title="全站排名" :value="home?.rankSummary?.globalRank || '-'" hint="主榜位置" />
      <StatCard title="班级排名" :value="home?.rankSummary?.classRank || '-'" hint="班内位置" />
    </div>

    <div class="panel surface">
      <div class="panel-head">
        <div class="button-row" style="width: auto">
          <MatrixMark label="S" value="Δ" tone="paper" />
          <div class="panel-title">最近场次</div>
        </div>
      </div>
      <div v-if="home?.recentSession" class="row-grid">
        <div class="inline-meta">
          <span>开始时间 {{ formatDateTime(home.recentSession.started_at || home.recentSession.startedAt) }}</span>
          <span>结束时间 {{ formatDateTime(home.recentSession.finished_at || home.recentSession.finishedAt) }}</span>
        </div>
        <div class="stats-grid">
          <StatCard title="展示总分" :value="formatScore(home.recentSession.raw_total_score ?? home.recentSession.rawTotalScore)" hint="20 题总展示分" />
          <StatCard title="内部做题分" :value="formatScore(home.recentSession.internal_score ?? home.recentSession.internalScore)" hint="用于计算长期 rating" />
          <StatCard title="Rating 变化" :value="formatScore(home.recentSession.rating_delta ?? home.recentSession.ratingDelta)" hint="本场次对长期评分的影响" />
        </div>
      </div>
      <div v-else class="subtle">暂无答题记录，点击“开始做题”创建第一个场次。</div>
    </div>

    <div class="panel surface">
      <div class="panel-head">
        <div>
          <div class="panel-title">历史做题记录</div>
        </div>
      </div>
      <div v-if="history.records?.length" class="row-grid">
        <div v-for="session in history.records" :key="session.id" class="history-row">
          <div class="inline-meta">
            <span>场次 {{ session.id }}</span>
            <span>状态 {{ session.status }}</span>
            <span>{{ formatDateTime(rowValue(session, 'startedAt', 'started_at')) }}</span>
            <span>作答 {{ rowValue(session, 'answeredItems', 'answered_items') }} / {{ rowValue(session, 'totalItems', 'total_items') }}</span>
            <span>展示分 {{ formatScore(rowValue(session, 'rawTotalScore', 'raw_total_score')) }}</span>
            <span>Rating Δ {{ formatScore(rowValue(session, 'ratingDelta', 'rating_delta')) }}</span>
          </div>
          <button class="button-ghost" @click="openSessionDetail(session)">
            {{ session.status === 'IN_PROGRESS' ? '继续做题' : '查看详情' }}
          </button>
        </div>
      </div>
      <div v-else class="subtle">暂无历史记录。</div>
      <div class="pagination-bar">
        <div class="inline-meta">
          <span>共 {{ history.total || 0 }} 场</span>
          <span>第 {{ historyPage.pageNo }} / {{ historyTotalPages }} 页</span>
        </div>
        <div class="pagination-controls">
          <button class="button-ghost pagination-button" :disabled="!historyCanPrev" @click="changeHistoryPage(historyPage.pageNo - 1)">上一页</button>
          <button class="button-ghost pagination-button" :disabled="!historyCanNext" @click="changeHistoryPage(historyPage.pageNo + 1)">下一页</button>
        </div>
      </div>
    </div>

    <div v-if="errorMessage" class="message-bar error">{{ errorMessage }}</div>
  </div>
</template>
