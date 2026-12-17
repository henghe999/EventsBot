<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ArrowRight, Play, Trophy } from '@lucide/vue'
import { fetchQuizSessions, startQuiz } from '../../api/quiz'
import { fetchStudentHome } from '../../api/student'
import TileMark from '../../components/TileMark.vue'
import EmptyState from '../../components/ui/EmptyState.vue'
import PaginationBar from '../../components/ui/PaginationBar.vue'
import SkeletonBlock from '../../components/ui/SkeletonBlock.vue'
import { sessionState, setUser } from '../../store/session'
import { toast } from '../../store/toast'
import {
  formatDateTime,
  formatDelta,
  formatScore,
  formatTodayHeader,
  sessionStatusLabel,
} from '../../utils/format'
import { normalizeSession, normalizeSessionList } from '../../utils/sessionNormalize'
import { getNextBandGap, getRatingBand, RATING_BANDS } from '../../utils/tier'

const router = useRouter()
const home = ref(null)
const history = ref({ records: [], total: 0 })
const historyPage = ref({ pageNo: 1, pageSize: 8 })
const initialLoading = ref(true)
const starting = ref(false)
const errorMessage = ref('')
const todayLabel = formatTodayHeader()

const currentRating = computed(() => home.value?.rating ?? sessionState.user?.rating ?? 0)
const recentSession = computed(() => normalizeSession(home.value?.recentSession))
const sessionRows = computed(() => normalizeSessionList(history.value.records))
const inProgressSession = computed(() => sessionRows.value.find((row) => row.status === 'IN_PROGRESS') || null)
const currentBand = computed(() => getRatingBand(currentRating.value))
const nextBandGap = computed(() => getNextBandGap(currentRating.value))
const issueNumber = computed(() => (Number(history.value.total) || 0) + (inProgressSession.value ? 0 : 1))

async function loadHome() {
  errorMessage.value = ''
  try {
    const [homeData, historyData] = await Promise.all([
      fetchStudentHome(),
      fetchQuizSessions({ pageNo: historyPage.value.pageNo, pageSize: historyPage.value.pageSize }),
    ])
    home.value = homeData
    history.value = historyData || { records: [], total: 0 }
    syncUserRating()
  } catch (error) {
    errorMessage.value = error?.message || '加载首页数据失败'
  } finally {
    initialLoading.value = false
  }
}

async function loadHistoryPage() {
  try {
    history.value = await fetchQuizSessions({
      pageNo: historyPage.value.pageNo,
      pageSize: historyPage.value.pageSize,
    })
  } catch (error) {
    toast.error(error?.message || '加载历史场次失败')
  }
}

function syncUserRating() {
  if (!sessionState.user || home.value?.rating === null || home.value?.rating === undefined) {
    return
  }
  setUser({ ...sessionState.user, rating: home.value.rating })
}

async function handleStartQuiz() {
  if (starting.value) {
    return
  }
  if (inProgressSession.value) {
    router.push(`/quiz/session/${inProgressSession.value.id}`)
    return
  }
  starting.value = true
  try {
    const data = await startQuiz()
    router.push(`/quiz/session/${data.sessionId}`)
  } catch (error) {
    toast.error(error?.message || '无法创建做题场次')
  } finally {
    starting.value = false
  }
}

function openSession(session) {
  if (session.status === 'IN_PROGRESS') {
    router.push(`/quiz/session/${session.id}`)
    return
  }
  router.push(`/quiz/result/${session.id}`)
}

function handlePageChange({ pageNo }) {
  historyPage.value.pageNo = pageNo
  loadHistoryPage()
}

function deltaClass(val) {
  const n = Number(val)
  if (!val && val !== 0) return ''
  if (n > 0) return 'delta-pos'
  if (n < 0) return 'delta-neg'
  return ''
}

onMounted(loadHome)
</script>

<template>
  <div class="page-stack">
    <!-- Date & Issue Subhead -->
    <div class="issue-bar">
      <span class="caption-text">
        {{ todayLabel }}<template v-if="sessionState.user?.className"> · {{ sessionState.user.className }}</template>
      </span>
      <span class="font-slab issue-no">No. {{ issueNumber }}</span>
    </div>

    <div v-if="errorMessage" class="notice-strip error" role="alert">{{ errorMessage }}</div>

    <!-- Warm Gray Puzzle Welcome Field (Single flat surface, zero nested cards) -->
    <section class="field-box welcome-field">
      <div class="welcome-copy">
        <TileMark :size="22" />
        <h2 class="page-heading">
          {{
            inProgressSession
              ? `继续场次 No. ${inProgressSession.id}`
              : `你好，${sessionState.user?.nickname || '同学'}`
          }}
        </h2>
        <p class="welcome-desc">
          <template v-if="inProgressSession">
            当前进度 {{ inProgressSession.answeredItems }} / {{ inProgressSession.totalItems }} 题，可随时回到题目继续作答。
          </template>
          <template v-else>
            每场 20 题，系统依据当前 Rating 实时校准题目难度。60 秒内答对可拿满 25 分时间分。
          </template>
        </p>
      </div>

      <div class="welcome-actions">
        <button type="button" class="pill-btn lg pill-primary" :disabled="starting" @click="handleStartQuiz">
          <Play class="icon-sm" />
          <span>
            {{ starting ? '正在生成场次...' : inProgressSession ? '继续做题' : '开始做题' }}
          </span>
        </button>
        <button type="button" class="pill-btn pill-outline" @click="router.push('/leaderboard')">
          <Trophy class="icon-sm" />
          <span>查看排行榜</span>
        </button>
      </div>
    </section>

    <!-- Stats Quartet (Single source of truth, zero duplicate stat cards) -->
    <section v-if="initialLoading" class="rule-box">
      <SkeletonBlock :rows="2" height="22px" />
    </section>
    <section v-else class="stats-quartet" aria-label="核心成绩概览">
      <div class="stat-cell">
        <div class="stat-num">{{ formatScore(currentRating) }}</div>
        <div class="stat-label">当前 Rating</div>
      </div>
      <div class="stat-cell">
        <div class="stat-num">
          <template v-if="home?.rankSummary?.globalRank">#{{ home.rankSummary.globalRank }}</template>
          <span v-else class="empty-dash">–</span>
        </div>
        <div class="stat-label">全站排名</div>
      </div>
      <div class="stat-cell">
        <div class="stat-num">
          <template v-if="home?.rankSummary?.classRank">#{{ home.rankSummary.classRank }}</template>
          <span v-else class="empty-dash">–</span>
        </div>
        <div class="stat-label">班级排名</div>
      </div>
      <div class="stat-cell">
        <div class="stat-num">{{ history.total || 0 }}</div>
        <div class="stat-label">累计场次</div>
      </div>
    </section>

    <!-- Connections-Style 4-Tier Grouping Bands (Zero Purple!) -->
    <section class="section-block">
      <div class="section-head">
        <h3 class="section-title">段位分组</h3>
        <span class="caption-text tabular-nums">
          当前处于「{{ currentBand.name }}」
          <template v-if="nextBandGap"> · 距{{ nextBandGap.nextName }}还差 {{ formatScore(nextBandGap.gap) }} 分</template>
          <template v-else> · 已达最高分组</template>
        </span>
      </div>
      <div class="tier-bands">
        <div
          v-for="band in RATING_BANDS"
          :key="band.key"
          class="band tier-band"
          :class="[band.bandClass, { 'is-active': band.key === currentBand.key }]"
        >
          <div class="tier-band-title">
            <span>{{ band.name }}</span>
            <span class="font-slab">{{ band.rangeLabel }}</span>
          </div>
          <div class="tier-band-sub">
            {{ band.key === currentBand.key ? `当前 · ${formatScore(currentRating)}` : band.summary }}
          </div>
        </div>
      </div>
    </section>

    <!-- Latest Completed Session Highlight (Compact hairline strip, not duplicate cards) -->
    <section v-if="recentSession" class="section-block">
      <div class="section-head">
        <h3 class="section-title">最近完赛摘要</h3>
        <button type="button" class="inline-link" @click="openSession(recentSession)">
          <span>查看逐题复盘</span>
          <ArrowRight class="icon-xs" />
        </button>
      </div>
      <div class="recent-strip">
        <div class="recent-cell">
          <span class="caption-text">场次</span>
          <strong class="font-slab">No. {{ recentSession.id }}</strong>
        </div>
        <div class="recent-cell">
          <span class="caption-text">展示总分</span>
          <strong class="font-slab">{{ formatScore(recentSession.rawTotalScore) }}</strong>
        </div>
        <div class="recent-cell">
          <span class="caption-text">内部做题分</span>
          <strong class="font-slab">{{ formatScore(recentSession.internalScore) }}</strong>
        </div>
        <div class="recent-cell">
          <span class="caption-text">Rating 变化</span>
          <strong class="font-slab" :class="deltaClass(recentSession.ratingDelta)">
            {{ formatDelta(recentSession.ratingDelta) }}
          </strong>
        </div>
        <div class="recent-cell">
          <span class="caption-text">完成时间</span>
          <strong class="tabular-nums">{{ formatDateTime(recentSession.finishedAt) }}</strong>
        </div>
      </div>
    </section>

    <!-- History Sessions Hairline Table -->
    <section class="section-block">
      <div class="section-head">
        <h3 class="section-title">历史场次</h3>
        <span class="caption-text">共 {{ history.total || 0 }} 场记录</span>
      </div>

      <SkeletonBlock v-if="initialLoading" :rows="4" height="20px" />

      <template v-else-if="sessionRows.length">
        <div class="hairline-list">
          <div v-for="session in sessionRows" :key="session.id" class="hairline-row history-item">
            <div class="history-left">
              <span class="font-slab history-no">No. {{ session.id }}</span>
              <div class="history-info">
                <div class="history-line-1">
                  <span class="status-tag">
                    <span
                      class="status-square"
                      :class="session.status === 'COMPLETED' ? 'on' : session.status === 'IN_PROGRESS' ? 'warn' : 'off'"
                    ></span>
                    {{ sessionStatusLabel(session.status) }}
                  </span>
                  <span class="tabular-nums">作答 {{ session.answeredItems }} / {{ session.totalItems }} 题</span>
                  <span v-if="session.status === 'COMPLETED'" class="tabular-nums">
                    展示分 {{ formatScore(session.rawTotalScore) }}
                  </span>
                  <span
                    v-if="session.ratingDelta !== null && session.ratingDelta !== undefined"
                    class="tabular-nums"
                    :class="deltaClass(session.ratingDelta)"
                  >
                    Rating {{ formatDelta(session.ratingDelta) }}
                  </span>
                </div>
                <div class="caption-text tabular-nums">{{ formatDateTime(session.startedAt) }}</div>
              </div>
            </div>

            <button
              type="button"
              class="pill-btn sm"
              :class="session.status === 'IN_PROGRESS' ? 'pill-primary' : 'pill-outline'"
              @click="openSession(session)"
            >
              {{ session.status === 'IN_PROGRESS' ? '继续做题' : '查看复盘' }}
            </button>
          </div>
        </div>

        <PaginationBar
          :total="history.total || 0"
          :page-no="historyPage.pageNo"
          :page-size="historyPage.pageSize"
          unit-label="场"
          @change="handlePageChange"
        />
      </template>

      <EmptyState
        v-else
        title="还没有做题记录"
        description="点击上方「开始做题」完成你的第一场 20 题自适应评测。"
      />
    </section>
  </div>
</template>

<style scoped>
.issue-bar {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  padding-bottom: 10px;
  border-bottom: 1px solid var(--rule);
}

.issue-no {
  font-size: 13px;
  font-weight: 700;
  color: var(--ink);
}

.welcome-field {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 24px;
  flex-wrap: wrap;
}

.welcome-copy {
  display: grid;
  gap: 10px;
  max-width: 560px;
}

.welcome-desc {
  font-size: 14px;
  color: #3f4246;
}

.welcome-actions {
  display: flex;
  flex-direction: column;
  gap: 10px;
  min-width: 176px;
}

.tier-bands {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 8px;
}

.tier-band {
  padding: 13px 14px;
  display: grid;
  gap: 4px;
}

.tier-band.is-active {
  outline: 2px solid var(--ink);
  outline-offset: -2px;
}

.tier-band-title {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 6px;
  font-size: 13px;
  font-weight: 800;
}

.tier-band-sub {
  font-size: 12px;
  font-weight: 600;
  opacity: 0.85;
}

.recent-strip {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(130px, 1fr));
  gap: 14px;
  padding: 16px 0;
  border-top: 1px solid var(--rule);
  border-bottom: 1px solid var(--rule);
}

.recent-cell {
  display: grid;
  gap: 4px;
}

.recent-cell strong {
  font-size: 16px;
  color: var(--ink);
}

.inline-link {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 13px;
  font-weight: 800;
  color: var(--ink);
}

.inline-link:hover {
  text-decoration: underline;
}

.history-left {
  display: flex;
  align-items: center;
  gap: 16px;
  min-width: 0;
}

.history-no {
  font-size: 16px;
  font-weight: 700;
  color: var(--ink);
  min-width: 82px;
}

.history-info {
  display: grid;
  gap: 4px;
  min-width: 0;
}

.history-line-1 {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  font-size: 14px;
  font-weight: 600;
  color: var(--ink);
}

@media (max-width: 768px) {
  .welcome-actions {
    width: 100%;
    flex-direction: row;
    flex-wrap: wrap;
  }

  .welcome-actions > .pill-btn {
    flex: 1 1 140px;
  }

  .tier-bands {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .history-left {
    flex-direction: column;
    align-items: flex-start;
    gap: 6px;
  }
}
</style>
