<script setup>
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import {
  BookOpen,
  Eye,
  EyeOff,
  FileSpreadsheet,
  KeyRound,
  Search,
  Upload,
  Users,
} from '@lucide/vue'
import {
  fetchClassStudents,
  fetchImportBatch,
  fetchQuestions,
  fetchStudentRatingDetail,
  fetchStudentSessionResult,
  fetchTeacherClasses,
  resetStudentPassword,
  updateQuestionStatus,
  updateStudentStatus,
  uploadQuestions,
} from '../../api/teacher'
import DataTable from '../../components/DataTable.vue'
import SessionReviewList from '../../components/SessionReviewList.vue'
import BaseDrawer from '../../components/ui/BaseDrawer.vue'
import BaseModal from '../../components/ui/BaseModal.vue'
import EmptyState from '../../components/ui/EmptyState.vue'
import PaginationBar from '../../components/ui/PaginationBar.vue'
import SkeletonBlock from '../../components/ui/SkeletonBlock.vue'
import { toast } from '../../store/toast'
import {
  formatDateTime,
  formatDelta,
  formatScore,
  questionTypeLabel,
} from '../../utils/format'
import { bindQuestionImageFallback } from '../../utils/imageFallback'
import { sanitizeHtml } from '../../utils/sanitizeHtml'
import { normalizeSessionList } from '../../utils/sessionNormalize'
import { CHAPTER_LIST, getChapterMeta, getRatingBand } from '../../utils/tier'
import { passwordRule } from '../../utils/validator'

const activeTab = ref('overview')
const classes = ref([])
const selectedClassId = ref(null)

// Questions state
const questions = ref({ records: [], total: 0 })
const questionsLoading = ref(false)
const qFilters = ref({ questionType: '', chapter: '', difficulty: '', status: '' })
const qPage = ref({ pageNo: 1, pageSize: 20 })
const tableRootRef = ref(null)
const previewQuestion = ref(null)
const previewModalBodyRef = ref(null)

// Import state
const dragActive = ref(false)
const uploading = ref(false)
const fileInputRef = ref(null)
const importResult = ref(null)

// Students state
const students = ref({ records: [], total: 0 })
const studentsLoading = ref(false)
const sFilters = ref({ keyword: '', status: '' })
const sPage = ref({ pageNo: 1, pageSize: 20 })

// Student detail drawer
const drawerOpen = ref(false)
const detailLoading = ref(false)
const ratingDetail = ref(null)
const selectedSessionResult = ref(null)
const sessionResultLoading = ref(false)

// Action modals (replace window.prompt)
const statusModal = ref({ open: false, student: null, targetStatus: 0, reason: '', submitting: false })
const pwModal = ref({ open: false, student: null, newPassword: '', showPw: false, error: '', submitting: false })

const initError = ref('')
const initialLoading = ref(true)

const questionColumns = [
  { key: 'id', label: 'ID', width: '72px' },
  { key: 'chapterCode', label: '章节', width: '130px' },
  { key: 'stem', label: '题干预览' },
  { key: 'questionType', label: '题型', width: '76px' },
  { key: 'difficultyLevel', label: '难度', width: '64px' },
  { key: 'status', label: '状态', width: '78px' },
  { key: 'actions', label: '操作', width: '148px' },
]

const studentColumns = [
  { key: 'username', label: '账号' },
  { key: 'nickname', label: '昵称' },
  { key: 'rating', label: 'Rating', width: '100px' },
  { key: 'completedSessions', label: '场次', width: '72px' },
  { key: 'status', label: '状态', width: '78px' },
  { key: 'actions', label: '操作', width: '240px' },
]

const normalizedDetailSessions = computed(() =>
  normalizeSessionList(ratingDetail.value?.sessions || []),
)

const chapterStatsList = computed(() => {
  return (ratingDetail.value?.chapterStats || []).map((item) => {
    const total = Number(item.totalCount ?? item.total_count ?? 0)
    const correct = Number(item.correctCount ?? item.correct_count ?? 0)
    const accuracy = total > 0 ? Math.round((correct / total) * 100) : 0
    const avgSec = Math.round(Number(item.avgUsedSeconds ?? item.avg_used_seconds ?? 0))
    const code = item.chapterCode ?? item.chapter_code
    return {
      ...getChapterMeta(code),
      total,
      correct,
      accuracy,
      avgSec,
    }
  })
})

async function loadClasses() {
  const data = await fetchTeacherClasses()
  classes.value = data.classes || []
  if (!selectedClassId.value && classes.value.length) {
    selectedClassId.value = classes.value[0].id
  }
}

async function loadQuestions() {
  questionsLoading.value = true
  try {
    questions.value = await fetchQuestions({
      questionType: qFilters.value.questionType || undefined,
      chapter: qFilters.value.chapter || undefined,
      difficulty: qFilters.value.difficulty || undefined,
      status: qFilters.value.status !== '' ? qFilters.value.status : undefined,
      pageNo: qPage.value.pageNo,
      pageSize: qPage.value.pageSize,
    })
    await nextTick()
    bindQuestionImageFallback(tableRootRef.value)
  } catch (error) {
    toast.error(error?.message || '加载题目列表失败')
  } finally {
    questionsLoading.value = false
  }
}

async function loadStudents() {
  if (!selectedClassId.value) {
    students.value = { records: [], total: 0 }
    return
  }
  studentsLoading.value = true
  try {
    students.value = await fetchClassStudents(selectedClassId.value, {
      keyword: sFilters.value.keyword.trim() || undefined,
      status: sFilters.value.status !== '' ? sFilters.value.status : undefined,
      pageNo: sPage.value.pageNo,
      pageSize: sPage.value.pageSize,
    })
  } catch (error) {
    toast.error(error?.message || '加载班级学生失败')
  } finally {
    studentsLoading.value = false
  }
}

function applyQuestionFilters() {
  qPage.value.pageNo = 1
  loadQuestions()
}

function resetQuestionFilters() {
  qFilters.value = { questionType: '', chapter: '', difficulty: '', status: '' }
  qPage.value.pageNo = 1
  loadQuestions()
}

function handleQuestionPageChange({ pageNo, pageSize }) {
  qPage.value.pageNo = pageNo
  qPage.value.pageSize = pageSize
  loadQuestions()
}

function applyStudentFilters() {
  sPage.value.pageNo = 1
  loadStudents()
}

function handleStudentPageChange({ pageNo, pageSize }) {
  sPage.value.pageNo = pageNo
  sPage.value.pageSize = pageSize
  loadStudents()
}

async function openQuestionPreview(row) {
  previewQuestion.value = row
  await nextTick()
  bindQuestionImageFallback(previewModalBodyRef.value)
}

async function toggleQuestion(row) {
  try {
    const nextStatus = row.status === 1 ? 0 : 1
    await updateQuestionStatus(row.id, { status: nextStatus })
    toast.success(`题目 #${row.id} 已${nextStatus === 1 ? '启用' : '禁用'}`)
    await loadQuestions()
  } catch (error) {
    toast.error(error?.message || '更新题目状态失败')
  }
}

async function processExcelFile(file) {
  if (!file || uploading.value) return
  if (!/\.(xlsx|xls)$/i.test(file.name)) {
    toast.error('仅支持 .xlsx 或 .xls 格式的 Excel 文件')
    return
  }
  uploading.value = true
  try {
    const formData = new FormData()
    formData.append('file', file)
    const res = await uploadQuestions(formData)
    importResult.value = res
    if (res?.batchId) {
      try {
        importResult.value.detail = await fetchImportBatch(res.batchId)
      } catch (err) {
        console.warn(err)
      }
    }
    toast.success(`导入完成：成功 ${res.successCount || 0} 题，失败 ${res.failedRows?.length || 0} 行`)
    qPage.value.pageNo = 1
    await loadQuestions()
  } catch (error) {
    toast.error(error?.message || '题库导入失败')
  } finally {
    uploading.value = false
    if (fileInputRef.value) {
      fileInputRef.value.value = ''
    }
  }
}

function handleFileSelect(event) {
  const file = event.target.files?.[0]
  processExcelFile(file)
}

function handleFileDrop(event) {
  dragActive.value = false
  const file = event.dataTransfer?.files?.[0]
  processExcelFile(file)
}

async function openStudentDetail(studentId) {
  drawerOpen.value = true
  detailLoading.value = true
  ratingDetail.value = null
  selectedSessionResult.value = null
  try {
    ratingDetail.value = await fetchStudentRatingDetail(studentId)
  } catch (error) {
    toast.error(error?.message || '加载学生学情详情失败')
    drawerOpen.value = false
  } finally {
    detailLoading.value = false
  }
}

async function openStudentSessionResult(session) {
  const studentId = ratingDetail.value?.profile?.userId
  if (!studentId || !session?.id) return
  sessionResultLoading.value = true
  try {
    selectedSessionResult.value = await fetchStudentSessionResult(studentId, session.id)
  } catch (error) {
    toast.error(error?.message || '加载场次逐题明细失败')
  } finally {
    sessionResultLoading.value = false
  }
}

function openStatusModal(row) {
  const nextStatus = row.status === 1 ? 0 : 1
  statusModal.value = {
    open: true,
    student: row,
    targetStatus: nextStatus,
    reason: nextStatus === 0 ? '教师后台禁用' : '教师后台恢复启用',
    submitting: false,
  }
}

async function submitStatusChange() {
  if (statusModal.value.submitting || !statusModal.value.student) return
  statusModal.value.submitting = true
  try {
    const { student, targetStatus, reason } = statusModal.value
    await updateStudentStatus(student.userId, {
      status: targetStatus,
      reason: reason.trim() || (targetStatus === 0 ? '教师禁用' : '教师启用'),
    })
    toast.success(`已${targetStatus === 1 ? '启用' : '禁用'}学生 ${student.nickname || student.username}`)
    statusModal.value.open = false
    await loadStudents()
  } catch (error) {
    toast.error(error?.message || '更新学生状态失败')
  } finally {
    statusModal.value.submitting = false
  }
}

function openPasswordModal(row) {
  pwModal.value = {
    open: true,
    student: row,
    newPassword: '',
    showPw: false,
    error: '',
    submitting: false,
  }
}

async function submitPasswordReset() {
  if (pwModal.value.submitting || !pwModal.value.student) return
  pwModal.value.error = ''
  try {
    passwordRule(pwModal.value.newPassword)
    pwModal.value.submitting = true
    await resetStudentPassword(pwModal.value.student.userId, {
      newPassword: pwModal.value.newPassword,
    })
    toast.success(`已重置 ${pwModal.value.student.nickname || pwModal.value.student.username} 的登录密码`)
    pwModal.value.open = false
  } catch (error) {
    pwModal.value.error = error?.message || '重置密码失败'
  } finally {
    pwModal.value.submitting = false
  }
}

watch(activeTab, async (tab) => {
  if (tab === 'questions') {
    await nextTick()
    bindQuestionImageFallback(tableRootRef.value)
  }
})

onMounted(async () => {
  try {
    await loadClasses()
    await Promise.all([loadQuestions(), loadStudents()])
  } catch (error) {
    initError.value = error?.message || '教师工作台初始化失败'
  } finally {
    initialLoading.value = false
  }
})
</script>

<template>
  <div class="page-stack">
    <div class="dash-head">
      <div>
        <h2 class="page-heading">教师后台</h2>
        <p class="muted-text" style="margin-top: 4px">题库管理、Excel 批量导入、班级学生与章节正确率诊断。</p>
      </div>
      <div class="segment-tabs" role="tablist" aria-label="教师功能切换">
        <button type="button" class="segment-tab" :class="{ active: activeTab === 'overview' }" @click="activeTab = 'overview'">概览</button>
        <button type="button" class="segment-tab" :class="{ active: activeTab === 'import' }" @click="activeTab = 'import'">导入题库</button>
        <button type="button" class="segment-tab" :class="{ active: activeTab === 'questions' }" @click="activeTab = 'questions'">题目列表</button>
        <button type="button" class="segment-tab" :class="{ active: activeTab === 'students' }" @click="activeTab = 'students'">学生管理</button>
      </div>
    </div>

    <div v-if="initError" class="notice-strip error" role="alert">{{ initError }}</div>

    <!-- TAB 1: OVERVIEW -->
    <template v-if="activeTab === 'overview'">
      <SkeletonBlock v-if="initialLoading" :rows="3" height="22px" />
      <template v-else>
        <section class="stats-quartet cols-3">
          <div class="stat-cell">
            <div class="stat-num">{{ classes.length }}</div>
            <div class="stat-label">可管理班级</div>
          </div>
          <div class="stat-cell">
            <div class="stat-num">{{ questions.total || 0 }}</div>
            <div class="stat-label">题库总题数</div>
          </div>
          <div class="stat-cell">
            <div class="stat-num">{{ students.total || 0 }}</div>
            <div class="stat-label">当前班学生数</div>
          </div>
        </section>

        <section class="section-block">
          <h3 class="section-title">快捷工作区</h3>
          <div class="hairline-list">
            <div class="hairline-row">
              <div class="quick-left">
                <span class="icon-swatch band-yellow"><FileSpreadsheet class="icon-sm" /></span>
                <div>
                  <div class="quick-title">Excel 批量导入题库</div>
                  <div class="caption-text">支持 CHOICE 与 BLANK 两种题型，自动校验表头与难度参数。</div>
                </div>
              </div>
              <button type="button" class="pill-btn sm pill-primary" @click="activeTab = 'import'">前往导入</button>
            </div>

            <div class="hairline-row">
              <div class="quick-left">
                <span class="icon-swatch band-green"><BookOpen class="icon-sm" /></span>
                <div>
                  <div class="quick-title">题库筛选与启停</div>
                  <div class="caption-text">按题型、6 大章节、难度与状态筛选，支持公式题干即时预览。</div>
                </div>
              </div>
              <button type="button" class="pill-btn sm pill-outline" @click="activeTab = 'questions'">管理题目</button>
            </div>

            <div class="hairline-row">
              <div class="quick-left">
                <span class="icon-swatch band-blue"><Users class="icon-sm" /></span>
                <div>
                  <div class="quick-title">班级学生与章节诊断</div>
                  <div class="caption-text">搜索学生、查看 6 大章节正确率色带、历史 Rating 变化与逐题复盘。</div>
                </div>
              </div>
              <button type="button" class="pill-btn sm pill-outline" @click="activeTab = 'students'">查看学生</button>
            </div>
          </div>
        </section>
      </template>
    </template>

    <!-- TAB 2: IMPORT -->
    <section v-if="activeTab === 'import'" class="section-block">
      <div
        class="drop-zone"
        :class="{ 'is-drag': dragActive, 'is-busy': uploading }"
        @dragover.prevent="dragActive = true"
        @dragleave.prevent="dragActive = false"
        @drop.prevent="handleFileDrop"
      >
        <input
          ref="fileInputRef"
          type="file"
          accept=".xlsx,.xls"
          class="sr-only"
          :disabled="uploading"
          @change="handleFileSelect"
        />
        <span class="icon-swatch band-yellow"><Upload class="icon-sm" /></span>
        <div class="drop-title">
          {{ uploading ? '正在解析并导入题库，大文件可能需要数十秒...' : '拖拽 Excel 题库文件到此处，或点击选择文件' }}
        </div>
        <p class="caption-text">
          必填列：question_type、chapter_code、stem、answer、difficulty_level、difficulty_theta（支持 .xlsx / .xls）
        </p>
        <button
          type="button"
          class="pill-btn pill-primary"
          :disabled="uploading"
          @click="fileInputRef?.click()"
        >
          {{ uploading ? '导入处理中...' : '选择 Excel 文件' }}
        </button>
      </div>

      <div v-if="importResult" class="section-block">
        <div class="field-box import-summary">
          <div class="import-summary-head">
            <span class="font-slab import-batch">Batch #{{ importResult.batchId }}</span>
            <span class="caption-text">本次导入完成</span>
          </div>
          <div class="stats-quartet cols-3" style="border-bottom: 0; padding-bottom: 0">
            <div class="stat-cell">
              <div class="stat-num">{{ importResult.successCount || 0 }}</div>
              <div class="stat-label">成功导入</div>
            </div>
            <div class="stat-cell">
              <div class="stat-num">{{ importResult.failedRows?.length || 0 }}</div>
              <div class="stat-label">失败行数</div>
            </div>
            <div class="stat-cell">
              <div class="stat-num">{{ (importResult.successCount || 0) + (importResult.failedRows?.length || 0) }}</div>
              <div class="stat-label">处理总行数</div>
            </div>
          </div>
        </div>

        <div v-if="importResult.failedRows?.length" class="section-block">
          <h3 class="section-title">失败行明细</h3>
          <div class="hairline-list">
            <div v-for="(item, idx) in importResult.failedRows" :key="`${item.rowNo}-${idx}`" class="hairline-row">
              <div>
                <strong class="font-slab">第 {{ item.rowNo }} 行</strong>
                <span class="caption-text" style="margin-left: 8px">{{ item.field || 'row' }}</span>
              </div>
              <span class="delta-neg" style="font-size: 13px">{{ item.message }}</span>
            </div>
          </div>
        </div>
      </div>
    </section>

    <!-- TAB 3: QUESTIONS -->
    <section v-if="activeTab === 'questions'" ref="tableRootRef" class="section-block">
      <form class="filter-bar" @submit.prevent="applyQuestionFilters">
        <select v-model="qFilters.questionType" class="select-input" aria-label="筛选题型">
          <option value="">全部题型</option>
          <option value="CHOICE">选择题 (CHOICE)</option>
          <option value="BLANK">填空题 (BLANK)</option>
        </select>

        <select v-model="qFilters.chapter" class="select-input" aria-label="筛选章节">
          <option value="">全部章节</option>
          <option v-for="ch in CHAPTER_LIST" :key="ch.code" :value="ch.code">
            {{ ch.name }} ({{ ch.code }})
          </option>
        </select>

        <select v-model="qFilters.difficulty" class="select-input" aria-label="筛选难度">
          <option value="">全部难度</option>
          <option v-for="lv in [1, 2, 3, 4, 5]" :key="lv" :value="lv">难度 Lv.{{ lv }}</option>
        </select>

        <select v-model="qFilters.status" class="select-input" aria-label="筛选状态">
          <option value="">全部状态</option>
          <option value="1">已启用</option>
          <option value="0">已禁用</option>
        </select>

        <button type="submit" class="pill-btn sm pill-primary" :disabled="questionsLoading">筛选</button>
        <button type="button" class="pill-btn sm pill-subtle" :disabled="questionsLoading" @click="resetQuestionFilters">重置</button>
      </form>

      <DataTable :columns="questionColumns" :rows="questions.records || []" empty-text="没有符合条件的题目">
        <template #cell-id="{ row }">
          <span class="font-slab">#{{ row.id }}</span>
        </template>
        <template #cell-chapterCode="{ row }">
          <span class="band mini-band" :class="getChapterMeta(row.chapterCode).bandClass">
            {{ getChapterMeta(row.chapterCode).name }}
          </span>
        </template>
        <template #cell-stem="{ row }">
          <div
            class="question-html question-html-compact stem-preview-cell"
            title="点击右侧预览查看完整题干"
            v-html="sanitizeHtml(row.stem || '')"
          ></div>
        </template>
        <template #cell-questionType="{ row }">
          <span>{{ questionTypeLabel(row.questionType) }}</span>
        </template>
        <template #cell-difficultyLevel="{ row }">
          <span class="font-slab">Lv.{{ row.difficultyLevel }}</span>
        </template>
        <template #cell-status="{ row }">
          <span class="status-tag">
            <span class="status-square" :class="row.status === 1 ? 'on' : 'off'"></span>
            {{ row.status === 1 ? '启用' : '禁用' }}
          </span>
        </template>
        <template #cell-actions="{ row }">
          <div class="action-row">
            <button type="button" class="pill-btn sm pill-subtle" @click="openQuestionPreview(row)">预览</button>
            <button type="button" class="pill-btn sm pill-outline" @click="toggleQuestion(row)">
              {{ row.status === 1 ? '禁用' : '启用' }}
            </button>
          </div>
        </template>
      </DataTable>

      <PaginationBar
        :total="questions.total || 0"
        :page-no="qPage.pageNo"
        :page-size="qPage.pageSize"
        :page-sizes="[10, 20, 30, 50]"
        :disabled="questionsLoading"
        show-jump
        show-size
        unit-label="题"
        @change="handleQuestionPageChange"
      />
    </section>

    <!-- TAB 4: STUDENTS -->
    <section v-if="activeTab === 'students'" class="section-block">
      <div class="section-head">
        <h3 class="section-title">班级学生</h3>
      </div>

      <form class="filter-bar" @submit.prevent="applyStudentFilters">
        <select v-model="selectedClassId" class="select-input" aria-label="选择班级" @change="applyStudentFilters">
          <option v-for="cls in classes" :key="cls.id" :value="cls.id">
            {{ cls.className }}
          </option>
        </select>

        <input
          v-model="sFilters.keyword"
          class="text-input"
          placeholder="搜索账号或昵称..."
        />

        <select v-model="sFilters.status" class="select-input" aria-label="筛选学生状态">
          <option value="">全部状态</option>
          <option value="1">已启用</option>
          <option value="0">已禁用</option>
        </select>

        <button type="submit" class="pill-btn sm pill-primary" :disabled="studentsLoading">
          <Search class="icon-xs" />
          <span>查询</span>
        </button>
      </form>

      <DataTable
        :columns="studentColumns"
        :rows="students.records || []"
        row-key="userId"
        empty-text="当前班级暂无符合条件的学生"
      >
        <template #cell-rating="{ row }">
          <strong class="font-slab">{{ formatScore(row.rating) }}</strong>
        </template>
        <template #cell-status="{ row }">
          <span class="status-tag">
            <span class="status-square" :class="row.status === 1 ? 'on' : 'off'"></span>
            {{ row.status === 1 ? '启用' : '禁用' }}
          </span>
        </template>
        <template #cell-actions="{ row }">
          <div class="action-row">
            <button type="button" class="pill-btn sm pill-primary" @click="openStudentDetail(row.userId)">学情</button>
            <button type="button" class="pill-btn sm pill-outline" @click="openStatusModal(row)">
              {{ row.status === 1 ? '禁用' : '启用' }}
            </button>
            <button type="button" class="pill-btn sm pill-subtle" @click="openPasswordModal(row)">
              <KeyRound class="icon-xs" />
              <span>重置密码</span>
            </button>
          </div>
        </template>
      </DataTable>

      <PaginationBar
        :total="students.total || 0"
        :page-no="sPage.pageNo"
        :page-size="sPage.pageSize"
        :page-sizes="[10, 20, 30, 50]"
        :disabled="studentsLoading"
        show-jump
        show-size
        unit-label="名学生"
        @change="handleStudentPageChange"
      />
    </section>

    <!-- Question Full Preview Modal -->
    <BaseModal
      :open="Boolean(previewQuestion)"
      :title="previewQuestion ? `题目 #${previewQuestion.id} 原文预览` : ''"
      :subtitle="
        previewQuestion
          ? `${getChapterMeta(previewQuestion.chapterCode).name} · ${questionTypeLabel(previewQuestion.questionType)} · Lv.${previewQuestion.difficultyLevel} · θ=${previewQuestion.difficultyTheta}`
          : ''
      "
      max-width="640px"
      @close="previewQuestion = null"
    >
      <div v-if="previewQuestion" ref="previewModalBodyRef" class="form-stack">
        <div class="band modal-chapter-band" :class="getChapterMeta(previewQuestion.chapterCode).bandClass">
          <span>{{ getChapterMeta(previewQuestion.chapterCode).name }} ({{ previewQuestion.chapterCode }})</span>
          <span class="font-slab">权重 {{ previewQuestion.difficultyWeight }}</span>
        </div>
        <div class="question-html" style="font-size: 16px; font-weight: 700" v-html="sanitizeHtml(previewQuestion.stem || '')"></div>
        <div class="caption-text tabular-nums">
          创建人：{{ previewQuestion.creatorUsername || '–' }} · 入库时间：{{ formatDateTime(previewQuestion.createdAt) }}
        </div>
      </div>
      <template #footer>
        <button type="button" class="pill-btn sm pill-primary" @click="previewQuestion = null">关闭</button>
      </template>
    </BaseModal>

    <!-- Student Status Modal (Replaces window.prompt) -->
    <BaseModal
      :open="statusModal.open"
      :title="`${statusModal.targetStatus === 0 ? '禁用' : '恢复启用'}学生账号`"
      :subtitle="statusModal.student ? `${statusModal.student.nickname || statusModal.student.username} (${statusModal.student.username})` : ''"
      @close="statusModal.open = false"
    >
      <form class="form-stack" @submit.prevent="submitStatusChange">
        <div class="field-group">
          <label class="field-label" for="stu-status-reason">变更原因（将写入审计日志）</label>
          <input id="stu-status-reason" v-model="statusModal.reason" class="text-input" placeholder="输入变更说明" />
        </div>
      </form>
      <template #footer>
        <button type="button" class="pill-btn sm pill-subtle" :disabled="statusModal.submitting" @click="statusModal.open = false">
          取消
        </button>
        <button
          type="button"
          class="pill-btn sm"
          :class="statusModal.targetStatus === 0 ? 'pill-danger' : 'pill-primary'"
          :disabled="statusModal.submitting"
          @click="submitStatusChange"
        >
          {{ statusModal.submitting ? '提交中...' : '确认提交' }}
        </button>
      </template>
    </BaseModal>

    <!-- Reset Student Password Modal (Replaces window.prompt) -->
    <BaseModal
      :open="pwModal.open"
      title="重置学生密码"
      :subtitle="pwModal.student ? `${pwModal.student.nickname || pwModal.student.username} (${pwModal.student.username})` : ''"
      @close="pwModal.open = false"
    >
      <form class="form-stack" @submit.prevent="submitPasswordReset">
        <div class="field-group">
          <label class="field-label" for="stu-new-pw">新密码</label>
          <div class="input-with-toggle">
            <input
              id="stu-new-pw"
              v-model="pwModal.newPassword"
              :type="pwModal.showPw ? 'text' : 'password'"
              class="text-input"
              placeholder="8-32 位，包含字母和数字"
            />
            <button type="button" class="input-toggle-btn" @click="pwModal.showPw = !pwModal.showPw">
              <EyeOff v-if="pwModal.showPw" class="icon-sm" />
              <Eye v-else class="icon-sm" />
            </button>
          </div>
        </div>
        <div v-if="pwModal.error" class="notice-strip error" role="alert">{{ pwModal.error }}</div>
      </form>
      <template #footer>
        <button type="button" class="pill-btn sm pill-subtle" :disabled="pwModal.submitting" @click="pwModal.open = false">
          取消
        </button>
        <button type="button" class="pill-btn sm pill-primary" :disabled="pwModal.submitting" @click="submitPasswordReset">
          {{ pwModal.submitting ? '重置中...' : '确认重置' }}
        </button>
      </template>
    </BaseModal>

    <!-- Student Rating & Chapter Insight Drawer -->
    <BaseDrawer
      :open="drawerOpen"
      :title="ratingDetail?.profile ? `${ratingDetail.profile.nickname || ratingDetail.profile.username} · 学情详情` : '学生学情详情'"
      :subtitle="ratingDetail?.profile ? `${ratingDetail.profile.className || ''} · ${getRatingBand(ratingDetail.profile.rating).name}` : ''"
      width="660px"
      @close="drawerOpen = false"
    >
      <SkeletonBlock v-if="detailLoading" :rows="6" height="22px" />

      <div v-else-if="ratingDetail" class="page-stack">
        <section class="stats-quartet cols-3">
          <div class="stat-cell">
            <div class="stat-num">{{ formatScore(ratingDetail.profile.rating) }}</div>
            <div class="stat-label">当前 Rating</div>
          </div>
          <div class="stat-cell">
            <div class="stat-num">{{ ratingDetail.profile.completedSessions || 0 }}</div>
            <div class="stat-label">完成场次</div>
          </div>
          <div class="stat-cell">
            <div class="stat-num">{{ formatScore(ratingDetail.profile.avgRawScore) }}</div>
            <div class="stat-label">场均展示分</div>
          </div>
        </section>

        <!-- Chapter Accuracy Bands (From backend chapterStats, sorted weakest-first) -->
        <section class="section-block">
          <div class="section-head">
            <h4 class="section-title">章节正确率诊断</h4>
            <span class="caption-text">按薄弱项由低到高排序</span>
          </div>
          <div v-if="chapterStatsList.length" class="chapter-bands-stack">
            <div v-for="ch in chapterStatsList" :key="ch.code" class="band chapter-stat-band" :class="ch.bandClass">
              <div>
                <div class="chapter-stat-name">{{ ch.name }} · {{ ch.code }}</div>
                <div class="chapter-stat-meta tabular-nums">
                  答对 {{ ch.correct }} / {{ ch.total }} 题 · 平均耗时 {{ ch.avgSec }}s
                </div>
              </div>
              <div class="font-slab chapter-stat-pct">{{ ch.accuracy }}%</div>
            </div>
          </div>
          <EmptyState v-else title="暂无章节作答统计" />
        </section>

        <!-- Recent Rating History -->
        <section class="section-block">
          <h4 class="section-title">最近 Rating 变动</h4>
          <div v-if="ratingDetail.ratingHistory?.length" class="hairline-list">
            <div v-for="item in ratingDetail.ratingHistory" :key="item.id" class="hairline-row">
              <span class="caption-text tabular-nums">{{ formatDateTime(item.createdAt) }}</span>
              <span class="tabular-nums" style="font-size: 13px">
                {{ formatScore(item.ratingBefore) }} → <strong>{{ formatScore(item.ratingAfter) }}</strong>
                <span
                  style="margin-left: 8px"
                  :class="Number(item.ratingDelta) >= 0 ? 'delta-pos' : 'delta-neg'"
                >
                  {{ formatDelta(item.ratingDelta) }}
                </span>
              </span>
            </div>
          </div>
          <EmptyState v-else title="暂无 Rating 变动记录" />
        </section>

        <!-- Recent Sessions + Drilldown -->
        <section class="section-block">
          <h4 class="section-title">近期场次</h4>
          <div v-if="normalizedDetailSessions.length" class="hairline-list">
            <div v-for="sess in normalizedDetailSessions" :key="sess.id" class="hairline-row">
              <div>
                <div style="font-size: 14px; font-weight: 700">
                  <span class="font-slab">No. {{ sess.id }}</span>
                  <span class="tabular-nums" style="margin-left: 10px">
                    展示分 {{ formatScore(sess.rawTotalScore) }}
                  </span>
                </div>
                <div class="caption-text tabular-nums">
                  {{ formatDateTime(sess.startedAt) }} · 作答 {{ sess.answeredItems }}/{{ sess.totalItems }}
                </div>
              </div>
              <button
                type="button"
                class="pill-btn sm pill-outline"
                :disabled="sessionResultLoading"
                @click="openStudentSessionResult(sess)"
              >
                逐题明细
              </button>
            </div>
          </div>
          <EmptyState v-else title="暂无作答场次" />
        </section>

        <section v-if="selectedSessionResult" class="section-block">
          <div class="field-box" style="padding: 14px 16px">
            <div class="font-slab" style="font-weight: 700; font-size: 15px">
              场次 No. {{ selectedSessionResult.summary.sessionId }} 明细
            </div>
            <div class="caption-text tabular-nums" style="margin-top: 4px">
              作答 {{ selectedSessionResult.summary.answeredItems }}/{{ selectedSessionResult.summary.totalItems }} ·
              展示分 {{ formatScore(selectedSessionResult.summary.rawTotalScore) }} ·
              Rating {{ formatScore(selectedSessionResult.summary.ratingBefore) }} → {{ formatScore(selectedSessionResult.summary.ratingAfter) }}
            </div>
          </div>
          <SessionReviewList
            :items="selectedSessionResult.itemResults || []"
            answer-label="学生答案"
            :show-expected="false"
          />
        </section>
      </div>
    </BaseDrawer>
  </div>
</template>

<style scoped>
.dash-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
  padding-bottom: 14px;
  border-bottom: 1px solid var(--rule);
}

.quick-left {
  display: flex;
  align-items: center;
  gap: 12px;
  min-width: 0;
}

.quick-title {
  font-size: 14px;
  font-weight: 800;
  color: var(--ink);
}

.drop-zone {
  border: 2px dashed var(--rule);
  border-radius: var(--radius-card);
  padding: 36px 20px;
  text-align: center;
  display: grid;
  justify-items: center;
  gap: 12px;
  background: var(--paper);
  transition: border-color 140ms ease, background-color 140ms ease;
}

.drop-zone.is-drag {
  border-color: var(--ink);
  background: var(--paper-subtle);
}

.drop-zone.is-busy {
  opacity: 0.72;
}

.drop-title {
  font-size: 15px;
  font-weight: 800;
  color: var(--ink);
}

.import-summary {
  display: grid;
  gap: 14px;
}

.import-summary-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
}

.import-batch {
  font-size: 16px;
  font-weight: 700;
}

.mini-band {
  display: inline-block;
  padding: 3px 9px;
  font-size: 12px;
  font-weight: 800;
  white-space: nowrap;
}

.stem-preview-cell {
  max-width: 340px;
}

.modal-chapter-band {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 8px 12px;
  font-size: 12px;
  font-weight: 800;
}

.chapter-bands-stack {
  display: grid;
  gap: 8px;
}

.chapter-stat-band {
  padding: 12px 16px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.chapter-stat-name {
  font-size: 13px;
  font-weight: 800;
}

.chapter-stat-meta {
  font-size: 12px;
  opacity: 0.8;
  margin-top: 2px;
}

.chapter-stat-pct {
  font-size: 22px;
  font-weight: 700;
  flex-shrink: 0;
}
</style>
