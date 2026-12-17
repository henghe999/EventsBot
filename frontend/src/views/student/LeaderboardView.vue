<script setup>
import { computed, onMounted, ref } from 'vue'
import { RefreshCw } from '@lucide/vue'
import { fetchClassLeaderboard, fetchGlobalLeaderboard } from '../../api/leaderboard'
import { fetchTeacherClasses } from '../../api/teacher'
import DataTable from '../../components/DataTable.vue'
import PaginationBar from '../../components/ui/PaginationBar.vue'
import SkeletonBlock from '../../components/ui/SkeletonBlock.vue'
import { sessionState } from '../../store/session'
import { formatScore } from '../../utils/format'
import { getRatingBand } from '../../utils/tier'

const mode = ref('global')
const page = ref({ pageNo: 1, pageSize: 20 })
const leaderboard = ref({ records: [], total: 0 })
const topThree = ref([])
const classOptions = ref([])
const selectedClassId = ref(sessionState.user?.classId || null)
const loading = ref(true)
const errorMessage = ref('')

const columns = [
  { key: 'rank', label: '排名', width: '76px' },
  { key: 'nickname', label: '学生' },
  { key: 'band', label: '段位', width: '110px' },
  { key: 'rating', label: 'Rating', width: '110px' },
  { key: 'className', label: '班级' },
  { key: 'completedSessions', label: '完成场次', width: '96px' },
  { key: 'avgRawScore', label: '场均分', width: '96px' },
]

const currentUserId = computed(() => sessionState.user?.userId ?? sessionState.user?.id ?? null)
const currentUsername = computed(() => sessionState.user?.username || '')

function isSelfRow(row) {
  if (!row) return false
  const rowUserId = row.userId ?? row.studentId ?? row.id
  if (currentUserId.value && rowUserId && String(rowUserId) === String(currentUserId.value)) {
    return true
  }
  if (currentUsername.value && row.username && row.username === currentUsername.value) {
    return true
  }
  return false
}

function rowClass(row) {
  return isSelfRow(row) ? 'is-self' : ''
}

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

async function fetchLeaderboardPage(targetPageNo, targetPageSize) {
  if (mode.value === 'class') {
    if (!selectedClassId.value) {
      return { records: [], total: 0 }
    }
    return fetchClassLeaderboard(selectedClassId.value, {
      pageNo: targetPageNo,
      pageSize: targetPageSize,
    })
  }
  return fetchGlobalLeaderboard({
    pageNo: targetPageNo,
    pageSize: targetPageSize,
  })
}

async function loadLeaderboard(refreshTop = false) {
  loading.value = true
  errorMessage.value = ''
  try {
    const data = await fetchLeaderboardPage(page.value.pageNo, page.value.pageSize)
    leaderboard.value = data || { records: [], total: 0 }
    if (page.value.pageNo === 1) {
      topThree.value = (leaderboard.value.records || []).slice(0, 3)
    } else if (refreshTop || !topThree.value.length) {
      const firstPage = await fetchLeaderboardPage(1, 3)
      topThree.value = (firstPage?.records || []).slice(0, 3)
    }
  } catch (error) {
    errorMessage.value = error?.message || '加载排行榜失败'
  } finally {
    loading.value = false
  }
}

async function setMode(nextMode) {
  if (mode.value === nextMode) return
  mode.value = nextMode
  page.value.pageNo = 1
  topThree.value = []
  await loadLeaderboard(true)
}

async function handleClassChange() {
  page.value.pageNo = 1
  topThree.value = []
  await loadLeaderboard(true)
}

async function handlePageChange({ pageNo, pageSize }) {
  page.value.pageNo = pageNo
  page.value.pageSize = pageSize
  await loadLeaderboard(false)
}

onMounted(async () => {
  try {
    await loadClasses()
  } catch (error) {
    errorMessage.value = error?.message || '加载班级列表失败'
  }
  await loadLeaderboard(true)
})
</script>

<template>
  <div class="page-stack">
    <div class="board-header">
      <div>
        <h2 class="page-heading">排行榜</h2>
        <p class="muted-text" style="margin-top: 4px">
          按长期 Rating 排序，共 <strong class="font-slab">{{ leaderboard.total || 0 }}</strong> 名学生上榜。
        </p>
      </div>

      <div class="board-controls">
        <div class="segment-tabs">
          <button type="button" class="segment-tab" :class="{ active: mode === 'global' }" @click="setMode('global')">
            全站榜
          </button>
          <button type="button" class="segment-tab" :class="{ active: mode === 'class' }" @click="setMode('class')">
            班级榜
          </button>
        </div>

        <select
          v-if="mode === 'class' && sessionState.user?.role !== 'STUDENT'"
          v-model="selectedClassId"
          class="select-input class-select"
          aria-label="选择班级"
          @change="handleClassChange"
        >
          <option v-for="item in classOptions" :key="item.id" :value="item.id">
            {{ item.className }}
          </option>
        </select>

        <button type="button" class="pill-btn sm pill-subtle" :disabled="loading" @click="loadLeaderboard(true)">
          <RefreshCw class="icon-xs" />
          <span>刷新</span>
        </button>
      </div>
    </div>

    <div v-if="errorMessage" class="notice-strip error" role="alert">{{ errorMessage }}</div>

    <!-- Fixed Top 3 Strip (Never changes when paginating to page 2+) -->
    <section v-if="topThree.length" class="top-strip" aria-label="前三名">
      <div
        v-for="(row, index) in topThree"
        :key="row.rank || index"
        class="top-card"
        :class="index === 0 ? 'top-first' : 'top-runner'"
      >
        <div class="top-card-left">
          <span class="font-slab top-rank">No. {{ row.rank }}</span>
          <div class="top-name">{{ row.nickname || row.username || '未命名学生' }}</div>
          <div class="caption-text">{{ row.className || '–' }}</div>
        </div>
        <div class="top-card-right">
          <div class="font-slab top-rating">{{ formatScore(row.rating) }}</div>
          <span class="band top-band" :class="getRatingBand(row.rating).bandClass">
            {{ getRatingBand(row.rating).name }}
          </span>
        </div>
      </div>
    </section>

    <SkeletonBlock v-if="loading && !leaderboard.records?.length" :rows="6" height="22px" />

    <section v-else class="section-block">
      <DataTable
        :columns="columns"
        :rows="leaderboard.records || []"
        :row-class="rowClass"
        empty-text="暂无排行榜数据"
      >
        <template #cell-rank="{ row }">
          <span class="font-slab rank-num">{{ row.rank }}</span>
        </template>
        <template #cell-nickname="{ row }">
          <div class="name-cell">
            <span v-if="isSelfRow(row)" class="tile tile-green self-tile">我</span>
            <strong>{{ row.nickname || row.username || '未命名学生' }}</strong>
          </div>
        </template>
        <template #cell-band="{ row }">
          <span class="band mini-band" :class="getRatingBand(row.rating).bandClass">
            {{ getRatingBand(row.rating).name }}
          </span>
        </template>
        <template #cell-rating="{ row }">
          <strong class="font-slab">{{ formatScore(row.rating) }}</strong>
        </template>
        <template #cell-avgRawScore="{ row }">
          <span class="tabular-nums">{{ formatScore(row.avgRawScore) }}</span>
        </template>
      </DataTable>

      <PaginationBar
        :total="leaderboard.total || 0"
        :page-no="page.pageNo"
        :page-size="page.pageSize"
        :page-sizes="[10, 20, 50, 100]"
        :disabled="loading"
        show-jump
        show-size
        unit-label="人"
        @change="handlePageChange"
      />
    </section>
  </div>
</template>

<style scoped>
.board-header {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
  padding-bottom: 14px;
  border-bottom: 1px solid var(--rule);
}

.board-controls {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.class-select {
  width: auto;
  min-width: 150px;
  min-height: 36px;
  padding: 6px 10px;
}

.top-strip {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px;
}

.top-card {
  border-radius: var(--radius-card);
  padding: 16px 18px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  min-width: 0;
}

.top-first {
  background: var(--field);
}

.top-runner {
  background: var(--paper);
  border: 1px solid var(--rule);
}

.top-card-left {
  display: grid;
  gap: 3px;
  min-width: 0;
}

.top-rank {
  font-size: 12px;
  font-weight: 700;
  color: var(--ink-2);
}

.top-name {
  font-size: 16px;
  font-weight: 900;
  color: var(--ink);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.top-card-right {
  display: grid;
  justify-items: end;
  gap: 6px;
  flex-shrink: 0;
}

.top-rating {
  font-size: 22px;
  font-weight: 700;
  color: var(--ink);
}

.top-band {
  padding: 2px 8px;
  font-size: 11px;
  font-weight: 800;
}

.rank-num {
  font-size: 16px;
  font-weight: 700;
  color: var(--ink);
}

.name-cell {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.self-tile {
  width: 20px;
  height: 20px;
  font-size: 11px;
}

.mini-band {
  display: inline-block;
  padding: 3px 9px;
  font-size: 12px;
  font-weight: 800;
}

@media (max-width: 768px) {
  .top-strip {
    grid-template-columns: 1fr;
  }
}
</style>
