<script setup>
import { computed, onMounted, ref } from 'vue'
import { Crown, Medal, Trophy } from '@lucide/vue'
import { fetchGlobalLeaderboard, fetchClassLeaderboard } from '../../api/leaderboard'
import { fetchTeacherClasses } from '../../api/teacher'
import DataTable from '../../components/DataTable.vue'
import { sessionState } from '../../store/session'
import { formatScore } from '../../utils/format'

const mode = ref('global')
const page = ref({ pageNo: 1, pageSize: 20 })
const jumpPage = ref(1)
const leaderboard = ref({ records: [], total: 0 })
const classOptions = ref([])
const selectedClassId = ref(sessionState.user?.classId || null)
const errorMessage = ref('')

const columns = [
  { key: 'rank', label: '排名' },
  { key: 'nickname', label: '昵称' },
  { key: 'rating', label: 'Rating' },
  { key: 'className', label: '班级' },
  { key: 'completedSessions', label: '完成场次' },
  { key: 'avgRawScore', label: '平均分' },
]

const totalPages = computed(() => Math.max(1, Math.ceil((leaderboard.value.total || 0) / page.value.pageSize)))
const hasRows = computed(() => (leaderboard.value.records || []).length > 0)
const canPrev = computed(() => hasRows.value && page.value.pageNo > 1)
const canNext = computed(() => hasRows.value && page.value.pageNo < totalPages.value)
const podiumRows = computed(() => (leaderboard.value.records || []).slice(0, 3))

async function loadClasses() {
  if (sessionState.user?.role === 'STUDENT') {
    return
  }
  const data = await fetchTeacherClasses()
  classOptions.value = data.classes || []
  if (!selectedClassId.value && classOptions.value.length) {
    selectedClassId.value = classOptions.value[0].id
  }
}

async function loadLeaderboard() {
  errorMessage.value = ''
  try {
    if (page.value.pageNo > totalPages.value && leaderboard.value.total > 0) {
      page.value.pageNo = totalPages.value
    }
    jumpPage.value = page.value.pageNo
    if (mode.value === 'class') {
      if (!selectedClassId.value) {
        leaderboard.value = { records: [], total: 0 }
        return
      }
      leaderboard.value = await fetchClassLeaderboard(selectedClassId.value, page.value)
      return
    }
    leaderboard.value = await fetchGlobalLeaderboard(page.value)
  } catch (error) {
    errorMessage.value = error.message || '加载排行榜失败'
  }
}

async function setMode(nextMode) {
  if (mode.value === nextMode) {
    return
  }
  mode.value = nextMode
  await resetAndLoad()
}

async function resetAndLoad() {
  page.value.pageNo = 1
  jumpPage.value = 1
  await loadLeaderboard()
}

async function changePage(nextPage) {
  const normalized = Math.min(Math.max(1, Number(nextPage) || 1), totalPages.value)
  if (normalized === page.value.pageNo) {
    jumpPage.value = normalized
    return
  }
  page.value.pageNo = normalized
  jumpPage.value = normalized
  await loadLeaderboard()
}

async function changePageSize(event) {
  page.value.pageSize = Number(event.target.value)
  await resetAndLoad()
}

async function submitJumpPage() {
  await changePage(jumpPage.value)
}

onMounted(async () => {
  await loadClasses()
  await loadLeaderboard()
})
</script>

<template>
  <div class="content-grid">
    <div class="panel surface leaderboard-hero">
      <div class="panel-head">
        <div>
          <div class="brand-tag">Rating 榜</div>
          <div class="page-title">排行榜</div>
          <div class="subtle">按当前 Rating 排序，班级榜跟随所选班级刷新。</div>
        </div>
        <div class="pill accent">
          <Trophy class="icon-sm" />
          共 {{ leaderboard.total || 0 }} 人
        </div>
      </div>
      <div v-if="podiumRows.length" class="leaderboard-podium">
        <div v-for="row in podiumRows" :key="row.rank || row.id" class="podium-card">
          <div class="pill accent">
            <Crown v-if="Number(row.rank) === 1" class="icon-sm" />
            <Medal v-else class="icon-sm" />
            第 {{ row.rank }} 名
          </div>
          <strong>{{ row.nickname || row.username || '未命名账户' }}</strong>
          <div class="subtle" style="margin-top: 8px">Rating {{ formatScore(row.rating) }}</div>
        </div>
      </div>
    </div>

    <div class="panel surface">
      <div class="panel-head">
        <div class="button-row">
          <button class="tab-button" :class="{ active: mode === 'global' }" @click="setMode('global')">全站榜</button>
          <button class="tab-button" :class="{ active: mode === 'class' }" @click="setMode('class')">班级榜</button>
          <select
            v-if="mode === 'class' && sessionState.user?.role !== 'STUDENT'"
            v-model="selectedClassId"
            @change="resetAndLoad"
          >
            <option v-for="item in classOptions" :key="item.id" :value="item.id">
              {{ item.className }}
            </option>
          </select>
        </div>
      </div>

      <DataTable :columns="columns" :rows="leaderboard.records || []" empty-text="暂无排行榜数据">
        <template #cell-rank="{ row }">
          <span class="rank-badge">{{ row.rank }}</span>
        </template>
        <template #cell-rating="{ row }">
          {{ formatScore(row.rating) }}
        </template>
        <template #cell-avgRawScore="{ row }">
          {{ formatScore(row.avgRawScore) }}
        </template>
      </DataTable>

      <div class="pagination-bar">
        <div class="inline-meta">
          <span>共 {{ leaderboard.total || 0 }} 条记录</span>
          <span>第 {{ page.pageNo }} / {{ totalPages }} 页</span>
        </div>
        <div class="pagination-controls">
          <button class="button-ghost pagination-button" :disabled="!canPrev" @click="changePage(1)">首页</button>
          <button class="button-ghost pagination-button" :disabled="!canPrev" @click="changePage(page.pageNo - 1)">上一页</button>
          <label class="pagination-jump">
            <span>页码</span>
            <input
              v-model.number="jumpPage"
              type="number"
              min="1"
              :max="totalPages"
              :disabled="!hasRows"
              @change="submitJumpPage"
              @keyup.enter="submitJumpPage"
            />
          </label>
          <button class="button-ghost pagination-button" :disabled="!canNext" @click="changePage(page.pageNo + 1)">下一页</button>
          <button class="button-ghost pagination-button" :disabled="!canNext" @click="changePage(totalPages)">末页</button>
          <label class="pagination-size">
            <span>每页</span>
            <select :value="page.pageSize" @change="changePageSize">
              <option :value="10">10</option>
              <option :value="20">20</option>
              <option :value="50">50</option>
              <option :value="100">100</option>
            </select>
          </label>
        </div>
      </div>
    </div>

    <div v-if="errorMessage" class="message-bar error">{{ errorMessage }}</div>
  </div>
</template>
