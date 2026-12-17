<script setup>
import { computed, nextTick, onMounted, ref } from 'vue'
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
import StatCard from '../../components/StatCard.vue'
import { formatDateTime, formatScore } from '../../utils/format'
import { bindQuestionImageFallback } from '../../utils/imageFallback'
import { sanitizeHtml } from '../../utils/sanitizeHtml'

const activeTab = ref('overview')
const classes = ref([])
const questions = ref({ records: [] })
const students = ref({ records: [] })
const ratingDetail = ref(null)
const selectedSessionResult = ref(null)
const selectedSessionLoading = ref(false)
const teacherRootRef = ref(null)
const importResult = ref(null)
const selectedClassId = ref(null)
const filters = ref({
  chapter: '',
  difficulty: '',
  status: '',
})
const questionPage = ref({ pageNo: 1, pageSize: 30 })
const questionJumpPage = ref(1)
const errorMessage = ref('')
const message = ref('')

const questionTotalPages = computed(() =>
  Math.max(1, Math.ceil((questions.value.total || 0) / questionPage.value.pageSize)),
)
const questionHasRows = computed(() => (questions.value.records || []).length > 0)
const questionCanPrev = computed(() => questionHasRows.value && questionPage.value.pageNo > 1)
const questionCanNext = computed(() => questionHasRows.value && questionPage.value.pageNo < questionTotalPages.value)

const questionColumns = [
  { key: 'id', label: 'ID' },
  { key: 'chapterCode', label: '章节' },
  { key: 'questionType', label: '题型' },
  { key: 'difficultyLevel', label: '难度' },
  { key: 'status', label: '状态' },
  { key: 'actions', label: '操作' },
]

const studentColumns = [
  { key: 'username', label: '用户名' },
  { key: 'nickname', label: '昵称' },
  { key: 'rating', label: 'Rating' },
  { key: 'completedSessions', label: '完成场次' },
  { key: 'status', label: '状态' },
  { key: 'actions', label: '操作' },
]

async function loadClasses() {
  const data = await fetchTeacherClasses()
  classes.value = data.classes || []
  if (!selectedClassId.value && classes.value.length) {
    selectedClassId.value = classes.value[0].id
  }
}

async function loadQuestions() {
  questions.value = await fetchQuestions({
    chapter: filters.value.chapter || undefined,
    difficulty: filters.value.difficulty || undefined,
    status: filters.value.status || undefined,
    pageNo: questionPage.value.pageNo,
    pageSize: questionPage.value.pageSize,
  })
  if ((questions.value.total || 0) === 0 && questionPage.value.pageNo !== 1) {
    questionPage.value.pageNo = 1
    questionJumpPage.value = 1
    return
  }
  if (questions.value.total > 0 && questionPage.value.pageNo > questionTotalPages.value) {
    questionPage.value.pageNo = questionTotalPages.value
    await loadQuestions()
    return
  }
  questionJumpPage.value = questionPage.value.pageNo
}

async function loadStudents() {
  if (!selectedClassId.value) {
    return
  }
  students.value = await fetchClassStudents(selectedClassId.value, { pageNo: 1, pageSize: 30 })
}

async function handleUpload(event) {
  message.value = ''
  errorMessage.value = ''
  try {
    const file = event.target.files?.[0]
    if (!file) {
      return
    }
    const formData = new FormData()
    formData.append('file', file)
    importResult.value = await uploadQuestions(formData)
    message.value = `导入完成，成功 ${importResult.value.successCount} 题`
    if (importResult.value.batchId) {
      importResult.value.detail = await fetchImportBatch(importResult.value.batchId)
    }
    questionPage.value.pageNo = 1
    await loadQuestions()
  } catch (error) {
    errorMessage.value = error.message || '导入失败'
  }
}

async function toggleQuestion(row) {
  try {
    await updateQuestionStatus(row.id, { status: row.status === 1 ? 0 : 1 })
    await loadQuestions()
  } catch (error) {
    errorMessage.value = error.message || '更新题目状态失败'
  }
}

async function showRatingDetail(studentId) {
  selectedSessionResult.value = null
  ratingDetail.value = await fetchStudentRatingDetail(studentId)
}

async function showStudentSessionResult(session) {
  const studentId = ratingDetail.value?.profile?.userId
  const sessionId = session?.id || session?.sessionId
  if (!studentId || !sessionId) {
    return
  }
  selectedSessionLoading.value = true
  errorMessage.value = ''
  try {
    selectedSessionResult.value = await fetchStudentSessionResult(studentId, sessionId)
    await nextTick()
    bindQuestionImageFallback(teacherRootRef.value)
  } catch (error) {
    errorMessage.value = error.message || '加载场次明细失败'
  } finally {
    selectedSessionLoading.value = false
  }
}

function applyQuestionFilters() {
  questionPage.value.pageNo = 1
  loadQuestions()
}

function changeQuestionPage(pageNo) {
  const normalized = Math.min(Math.max(1, Number(pageNo) || 1), questionTotalPages.value)
  if (normalized === questionPage.value.pageNo) {
    return
  }
  questionPage.value.pageNo = normalized
  loadQuestions()
}

function changeQuestionPageSize(event) {
  questionPage.value.pageSize = Number(event.target.value)
  questionPage.value.pageNo = 1
  loadQuestions()
}

function submitQuestionJumpPage() {
  changeQuestionPage(questionJumpPage.value)
}

function rowValue(row, camelKey, snakeKey) {
  return row?.[camelKey] ?? row?.[snakeKey]
}

function correctAnswerKeys(item) {
  return (item?.correctAnswers || []).map((value) => String(value))
}

function isCorrectOption(item, option) {
  return correctAnswerKeys(item).includes(String(option.optionKey))
}

function isSelectedOption(item, option) {
  return String(item?.answer || '') === String(option.optionKey)
}

function resultOptionClass(item, option) {
  return {
    correct: isCorrectOption(item, option),
    wrong: isSelectedOption(item, option) && !isCorrectOption(item, option),
    selected: isSelectedOption(item, option),
  }
}

async function toggleStudent(row) {
  const status = row.status === 1 ? 0 : 1
  const reason = window.prompt('请输入状态变更原因', status === 0 ? '教师后台禁用' : '恢复启用')
  if (reason === null) {
    return
  }
  await updateStudentStatus(row.userId, { status, reason })
  await loadStudents()
}

async function handleResetPassword(row) {
  const newPassword = window.prompt('请输入新的学生密码')
  if (!newPassword) {
    return
  }
  await resetStudentPassword(row.userId, { newPassword })
  message.value = `已重置 ${row.nickname} 的密码`
}

onMounted(async () => {
  try {
    await loadClasses()
    await Promise.all([loadQuestions(), loadStudents()])
  } catch (error) {
    errorMessage.value = error.message || '教师后台初始化失败'
  }
})
</script>

<template>
  <div ref="teacherRootRef" class="content-grid">
    <div class="panel surface">
      <div class="panel-head">
        <div>
          <div class="brand-tag">教师工作台</div>
          <div class="page-title">教师后台</div>
          <div class="subtle">题库、班级学生与 Rating 详情。</div>
        </div>
        <div class="tabs">
          <button class="tab-button" :class="{ active: activeTab === 'overview' }" @click="activeTab = 'overview'">概览</button>
          <button class="tab-button" :class="{ active: activeTab === 'import' }" @click="activeTab = 'import'">导入题库</button>
          <button class="tab-button" :class="{ active: activeTab === 'questions' }" @click="activeTab = 'questions'">题目列表</button>
          <button class="tab-button" :class="{ active: activeTab === 'students' }" @click="activeTab = 'students'">学生管理</button>
        </div>
      </div>

      <div v-if="activeTab === 'overview'" class="stats-grid">
        <StatCard title="可管理班级" :value="classes.length" hint="教师只可操作自己负责班级" />
        <StatCard title="题库条目" :value="questions.total || questions.records?.length || 0" hint="支持启用/禁用和筛选" />
        <StatCard title="班级学生数" :value="students.total || students.records?.length || 0" hint="可查看状态、rating 和历史场次" />
      </div>

      <div v-if="activeTab === 'import'" class="row-grid">
        <div class="surface panel">
          <div class="panel-title">上传 Excel 题库</div>
          <div class="subtle" style="margin-top: 10px">表头需符合项目文档约定，支持 CHOICE 和 BLANK 两种题型。</div>
          <div class="form-grid" style="margin-top: 18px">
            <input type="file" accept=".xlsx,.xls" @change="handleUpload" />
          </div>
        </div>
        <div v-if="importResult" class="surface panel">
          <div class="panel-title">导入结果</div>
          <div class="inline-meta" style="margin-top: 12px">
            <span>批次 {{ importResult.batchId }}</span>
            <span>成功 {{ importResult.successCount }}</span>
            <span>失败 {{ importResult.failedRows?.length || 0 }}</span>
          </div>
          <div v-if="importResult.failedRows?.length" class="row-grid" style="margin-top: 16px">
            <div v-for="item in importResult.failedRows" :key="`${item.rowNo}-${item.field}`" class="message-bar error">
              第 {{ item.rowNo }} 行 / {{ item.field }}：{{ item.message }}
            </div>
          </div>
        </div>
      </div>

      <div v-if="activeTab === 'questions'" class="row-grid">
        <div class="button-row">
          <input v-model="filters.chapter" placeholder="章节代码，如 MAT" />
          <input v-model="filters.difficulty" placeholder="难度 1-5" />
          <input v-model="filters.status" placeholder="状态 0/1" />
          <button class="button-secondary" @click="applyQuestionFilters">筛选题目</button>
        </div>
        <DataTable :columns="questionColumns" :rows="questions.records || []" empty-text="暂无题目数据">
          <template #cell-status="{ row }">
            <span class="pill" :class="row.status === 1 ? 'brand' : 'danger'">
              {{ row.status === 1 ? '启用' : '禁用' }}
            </span>
          </template>
          <template #cell-actions="{ row }">
            <button class="button-ghost" @click="toggleQuestion(row)">
              {{ row.status === 1 ? '禁用' : '启用' }}
            </button>
          </template>
        </DataTable>
        <div class="pagination-bar">
          <div class="inline-meta">
            <span>共 {{ questions.total || 0 }} 题</span>
            <span>第 {{ questionPage.pageNo }} / {{ questionTotalPages }} 页</span>
          </div>
          <div class="pagination-controls">
            <button class="button-ghost pagination-button" :disabled="!questionCanPrev" @click="changeQuestionPage(1)">首页</button>
            <button class="button-ghost pagination-button" :disabled="!questionCanPrev" @click="changeQuestionPage(questionPage.pageNo - 1)">上一页</button>
            <label class="pagination-jump">
              页码
              <input
                v-model.number="questionJumpPage"
                type="number"
                min="1"
                :max="questionTotalPages"
                @change="submitQuestionJumpPage"
                @keyup.enter="submitQuestionJumpPage"
              />
            </label>
            <button class="button-ghost pagination-button" :disabled="!questionCanNext" @click="changeQuestionPage(questionPage.pageNo + 1)">下一页</button>
            <button class="button-ghost pagination-button" :disabled="!questionCanNext" @click="changeQuestionPage(questionTotalPages)">末页</button>
            <label class="pagination-size">
              每页
              <select :value="questionPage.pageSize" @change="changeQuestionPageSize">
                <option :value="10">10</option>
                <option :value="20">20</option>
                <option :value="30">30</option>
                <option :value="50">50</option>
              </select>
            </label>
          </div>
        </div>
      </div>

      <div v-if="activeTab === 'students'" class="row-grid two">
        <div class="surface panel">
          <div class="panel-head">
            <div class="panel-title">班级学生</div>
            <select v-model="selectedClassId" @change="loadStudents">
              <option v-for="item in classes" :key="item.id" :value="item.id">
                {{ item.className }}
              </option>
            </select>
          </div>
          <DataTable :columns="studentColumns" :rows="students.records || []" empty-text="暂无学生数据">
            <template #cell-rating="{ row }">
              {{ formatScore(row.rating) }}
            </template>
            <template #cell-status="{ row }">
              <span class="pill" :class="row.status === 1 ? 'brand' : 'danger'">
                {{ row.status === 1 ? '启用' : '禁用' }}
              </span>
            </template>
            <template #cell-actions="{ row }">
              <div class="button-row">
                <button class="button-ghost" @click="showRatingDetail(row.userId)">详情</button>
                <button class="button-secondary" @click="toggleStudent(row)">{{ row.status === 1 ? '禁用' : '启用' }}</button>
                <button class="button-danger" @click="handleResetPassword(row)">重置密码</button>
              </div>
            </template>
          </DataTable>
        </div>

        <div class="surface panel">
          <div class="panel-title">Rating 详情</div>
          <div v-if="ratingDetail" class="row-grid" style="margin-top: 14px">
            <div class="inline-meta">
              <span>{{ ratingDetail.profile.nickname }}</span>
              <span>当前 rating {{ formatScore(ratingDetail.profile.rating) }}</span>
              <span>班级 {{ ratingDetail.profile.className }}</span>
            </div>
            <div class="stats-grid">
              <StatCard title="完成场次" :value="ratingDetail.profile.completedSessions || 0" hint="长期成长轨迹" />
              <StatCard title="平均展示分" :value="formatScore(ratingDetail.profile.avgRawScore)" hint="单场展示分均值" />
              <StatCard title="历史变动数" :value="ratingDetail.ratingHistory?.length || 0" hint="最近 rating 更新记录" />
            </div>
            <div class="surface panel">
              <div class="panel-title">最近 Rating 变化</div>
              <div class="row-grid" style="margin-top: 12px">
                <div v-for="item in ratingDetail.ratingHistory || []" :key="item.id" class="inline-meta">
                  <span>{{ formatDateTime(item.createdAt) }}</span>
                  <span>{{ formatScore(item.ratingBefore) }} -> {{ formatScore(item.ratingAfter) }}</span>
                  <span>Δ {{ formatScore(item.ratingDelta) }}</span>
                </div>
              </div>
            </div>
            <div class="surface panel">
              <div class="panel-title">历史场次</div>
              <div class="row-grid" style="margin-top: 12px">
                <div v-for="session in ratingDetail.sessions || []" :key="session.id" class="history-row">
                  <div class="inline-meta">
                    <span>场次 {{ session.id }}</span>
                    <span>{{ formatDateTime(rowValue(session, 'startedAt', 'started_at')) }}</span>
                    <span>作答 {{ rowValue(session, 'answeredItems', 'answered_items') }} / {{ rowValue(session, 'totalItems', 'total_items') }}</span>
                    <span>展示分 {{ formatScore(rowValue(session, 'rawTotalScore', 'raw_total_score')) }}</span>
                    <span>Rating Δ {{ formatScore(rowValue(session, 'ratingDelta', 'rating_delta')) }}</span>
                  </div>
                  <button class="button-ghost" :disabled="selectedSessionLoading" @click="showStudentSessionResult(session)">
                    查看明细
                  </button>
                </div>
              </div>
            </div>
            <div v-if="selectedSessionResult" class="surface panel">
              <div class="panel-title">场次 {{ selectedSessionResult.summary.sessionId }} 明细</div>
              <div class="inline-meta" style="margin-top: 12px">
                <span>作答 {{ selectedSessionResult.summary.answeredItems }} / {{ selectedSessionResult.summary.totalItems }}</span>
                <span>展示分 {{ formatScore(selectedSessionResult.summary.rawTotalScore) }}</span>
                <span>Rating {{ formatScore(selectedSessionResult.summary.ratingBefore) }} -> {{ formatScore(selectedSessionResult.summary.ratingAfter) }}</span>
              </div>
              <div class="row-grid" style="margin-top: 14px">
                <div v-for="item in selectedSessionResult.itemResults || []" :key="item.itemNo" class="result-item">
                  <div class="inline-meta">
                    <span>第 {{ item.itemNo }} 题</span>
                    <span>章节 {{ item.question.chapterCode }}</span>
                    <span :class="item.answer ? (item.isCorrect ? 'text-success' : 'text-danger') : ''">
                      {{ item.answer ? (item.isCorrect ? '正确' : '错误') : '未作答' }}
                    </span>
                    <span>用时 {{ item.usedSeconds ?? '-' }} 秒</span>
                    <span>得分 {{ item.rawScore ?? '-' }}</span>
                  </div>
                  <div class="question-html result-stem" v-html="sanitizeHtml(item.question?.stem || '')"></div>
                  <div v-if="item.question?.questionType === 'CHOICE'" class="choice-grid result-choice-grid">
                    <div
                      v-for="option in item.question.options || []"
                      :key="option.optionKey"
                      class="choice-option result-choice-option"
                      :class="resultOptionClass(item, option)"
                    >
                      <strong>{{ option.optionKey }}.</strong>
                      <span class="question-html option-html" v-html="sanitizeHtml(option.optionText || '')"></span>
                    </div>
                  </div>
                  <div class="answer-summary">
                    <span>学生答案：{{ item.answer || '-' }}</span>
                    <span>正确答案：{{ correctAnswerKeys(item).join('；') || '-' }}</span>
                  </div>
                </div>
              </div>
            </div>
          </div>
          <div v-else class="subtle" style="margin-top: 14px">点击学生行中的“详情”查看 rating 历史与章节表现。</div>
        </div>
      </div>

      <div v-if="message" class="message-bar success">{{ message }}</div>
      <div v-if="errorMessage" class="message-bar error">{{ errorMessage }}</div>
    </div>
  </div>
</template>
