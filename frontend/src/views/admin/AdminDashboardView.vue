<script setup>
import { onMounted, reactive, ref } from 'vue'
import { Eye, EyeOff, Search } from '@lucide/vue'
import {
  createClass,
  createTeacher,
  fetchConfigs,
  fetchTeachers,
  updateClass,
  updateConfig,
  updateTeacherStatus,
} from '../../api/admin'
import { fetchTeacherClasses } from '../../api/teacher'
import DataTable from '../../components/DataTable.vue'
import BaseModal from '../../components/ui/BaseModal.vue'
import PaginationBar from '../../components/ui/PaginationBar.vue'
import SkeletonBlock from '../../components/ui/SkeletonBlock.vue'
import { toast } from '../../store/toast'
import { passwordRule, required, usernameRule } from '../../utils/validator'

const CONFIG_HINTS = {
  'quiz.totalItems': '每场刷题固定题目总数',
  'score.fullTimeSeconds': '满时间分阈值（秒），此时间内答对获满 25 时间分',
  'score.zeroTimeSeconds': '时间分归零阈值（秒），超过此时间仅获 75 基础分',
  'rating.initial': '新注册学生初始 Rating',
  'rating.min': '学生 Rating 允许下限',
  'rating.max': '学生 Rating 允许上限',
  'rating.k.new': '新手阶段 Elo K 系数（完成 < 10 场）',
  'rating.k.middle': '进阶阶段 Elo K 系数（完成 10–49 场）',
  'rating.k.stable': '稳定阶段 Elo K 系数（完成 ≥ 50 场）',
  'rating.delta.max': '单场 Rating 最大涨跌幅度上限',
  'selection.p.min': '自适应选题优先目标正确率下限',
  'selection.p.max': '自适应选题优先目标正确率上限',
  'answer.defaultTolerance': '数值填空题默认误差容差',
}

const activeTab = ref('teachers')
const initialLoading = ref(true)
const initError = ref('')

// Teachers state
const teacherList = ref({ records: [], total: 0 })
const allTeachers = ref([])
const teachersLoading = ref(false)
const tFilters = ref({ keyword: '', status: '' })
const tPage = ref({ pageNo: 1, pageSize: 20 })
const teacherForm = reactive({ username: '', nickname: '', password: '' })
const showTeacherPw = ref(false)
const creatingTeacher = ref(false)
const teacherFormError = ref('')

// Classes state
const classes = ref([])
const classForm = reactive({ className: '', classCode: '', teacherId: '' })
const creatingClass = ref(false)
const classFormError = ref('')
const editClassModal = ref({ open: false, id: null, className: '', teacherId: '', status: 1, submitting: false })

// Configs state
const configs = ref([])
const configDrafts = reactive({})
const savingConfigKey = ref('')

// Confirm status modal
const confirmModal = ref({ open: false, title: '', subtitle: '', onConfirm: null, submitting: false })

const teacherColumns = [
  { key: 'username', label: '账号' },
  { key: 'nickname', label: '昵称' },
  { key: 'status', label: '状态', width: '84px' },
  { key: 'actions', label: '操作', width: '110px' },
]

const classColumns = [
  { key: 'className', label: '班级名称' },
  { key: 'classCode', label: '邀请码', width: '120px' },
  { key: 'teacherNickname', label: '负责教师' },
  { key: 'status', label: '状态', width: '84px' },
  { key: 'actions', label: '操作', width: '150px' },
]

async function loadTeachers() {
  teachersLoading.value = true
  try {
    teacherList.value = await fetchTeachers({
      keyword: tFilters.value.keyword.trim() || undefined,
      status: tFilters.value.status !== '' ? tFilters.value.status : undefined,
      pageNo: tPage.value.pageNo,
      pageSize: tPage.value.pageSize,
    })
  } catch (error) {
    toast.error(error?.message || '加载教师列表失败')
  } finally {
    teachersLoading.value = false
  }
}

async function loadReferenceData() {
  const [allTeacherRes, classRes, configRes] = await Promise.all([
    fetchTeachers({ pageNo: 1, pageSize: 200 }),
    fetchTeacherClasses(),
    fetchConfigs(),
  ])
  allTeachers.value = allTeacherRes?.records || []
  classes.value = classRes?.classes || []
  configs.value = configRes?.configs || []
  configs.value.forEach((item) => {
    configDrafts[item.configKey] = item.configValue
  })
}

async function loadAll() {
  await Promise.all([loadTeachers(), loadReferenceData()])
}

function applyTeacherFilters() {
  tPage.value.pageNo = 1
  loadTeachers()
}

function handleTeacherPageChange({ pageNo, pageSize }) {
  tPage.value.pageNo = pageNo
  tPage.value.pageSize = pageSize
  loadTeachers()
}

async function handleCreateTeacher() {
  if (creatingTeacher.value) return
  teacherFormError.value = ''
  try {
    required(teacherForm.username, '教师账号')
    usernameRule(teacherForm.username)
    required(teacherForm.nickname, '昵称')
    passwordRule(teacherForm.password)
    creatingTeacher.value = true
    await createTeacher({
      username: teacherForm.username.trim(),
      nickname: teacherForm.nickname.trim(),
      password: teacherForm.password,
    })
    teacherForm.username = ''
    teacherForm.nickname = ''
    teacherForm.password = ''
    toast.success('教师账号已创建')
    await loadAll()
  } catch (error) {
    teacherFormError.value = error?.message || '创建教师失败'
  } finally {
    creatingTeacher.value = false
  }
}

function askToggleTeacher(row) {
  const nextStatus = row.status === 1 ? 0 : 1
  confirmModal.value = {
    open: true,
    title: `${nextStatus === 0 ? '禁用' : '启用'}教师账号`,
    subtitle: `${row.nickname || row.username} (${row.username})`,
    submitting: false,
    onConfirm: async () => {
      await updateTeacherStatus(row.id, {
        status: nextStatus,
        reason: nextStatus === 0 ? '管理员后台禁用' : '管理员后台启用',
      })
      toast.success(`教师 ${row.nickname || row.username} 已${nextStatus === 1 ? '启用' : '禁用'}`)
      await loadAll()
    },
  }
}

async function handleCreateClass() {
  if (creatingClass.value) return
  classFormError.value = ''
  try {
    required(classForm.className, '班级名称')
    required(classForm.classCode, '邀请码')
    if (!classForm.teacherId) {
      throw new Error('请选择负责教师')
    }
    creatingClass.value = true
    await createClass({
      className: classForm.className.trim(),
      classCode: classForm.classCode.trim(),
      teacherId: Number(classForm.teacherId),
    })
    classForm.className = ''
    classForm.classCode = ''
    classForm.teacherId = ''
    toast.success('班级已创建')
    await loadReferenceData()
  } catch (error) {
    classFormError.value = error?.message || '创建班级失败'
  } finally {
    creatingClass.value = false
  }
}

function openEditClass(row) {
  editClassModal.value = {
    open: true,
    id: row.id,
    className: row.className,
    teacherId: row.teacherId,
    status: row.status,
    submitting: false,
  }
}

async function submitEditClass() {
  if (editClassModal.value.submitting) return
  try {
    required(editClassModal.value.className, '班级名称')
    editClassModal.value.submitting = true
    await updateClass(editClassModal.value.id, {
      className: editClassModal.value.className.trim(),
      teacherId: Number(editClassModal.value.teacherId),
      status: editClassModal.value.status,
    })
    toast.success('班级信息已更新')
    editClassModal.value.open = false
    await loadReferenceData()
  } catch (error) {
    toast.error(error?.message || '更新班级失败')
  } finally {
    editClassModal.value.submitting = false
  }
}

function askToggleClass(row) {
  const nextStatus = row.status === 1 ? 0 : 1
  confirmModal.value = {
    open: true,
    title: `${nextStatus === 0 ? '禁用' : '启用'}班级`,
    subtitle: `${row.className}（邀请码 ${row.classCode}）`,
    submitting: false,
    onConfirm: async () => {
      await updateClass(row.id, {
        className: row.className,
        teacherId: row.teacherId,
        status: nextStatus,
      })
      toast.success(`班级 ${row.className} 已${nextStatus === 1 ? '启用' : '禁用'}`)
      await loadReferenceData()
    },
  }
}

async function executeConfirm() {
  if (confirmModal.value.submitting || !confirmModal.value.onConfirm) return
  confirmModal.value.submitting = true
  try {
    await confirmModal.value.onConfirm()
    confirmModal.value.open = false
  } catch (error) {
    toast.error(error?.message || '操作失败')
  } finally {
    confirmModal.value.submitting = false
  }
}

async function saveConfig(key) {
  if (savingConfigKey.value) return
  const val = String(configDrafts[key] ?? '').trim()
  if (!val) {
    toast.error(`${key} 的配置值不能为空`)
    return
  }
  savingConfigKey.value = key
  try {
    await updateConfig(key, { value: val })
    toast.success(`配置 ${key} 已保存`)
    await loadReferenceData()
  } catch (error) {
    toast.error(error?.message || `保存配置 ${key} 失败`)
  } finally {
    savingConfigKey.value = ''
  }
}

function configDescription(item) {
  if (item.description && item.description !== item.configKey) {
    return item.description
  }
  return CONFIG_HINTS[item.configKey] || '系统运行参数'
}

onMounted(async () => {
  try {
    await loadAll()
  } catch (error) {
    initError.value = error?.message || '管理员后台初始化失败'
  } finally {
    initialLoading.value = false
  }
})
</script>

<template>
  <div class="page-stack">
    <div class="dash-head">
      <div>
        <h2 class="page-heading">管理员后台</h2>
        <p class="muted-text" style="margin-top: 4px">管理教师账号、教学班级与全局自适应计分参数。</p>
      </div>
      <div class="segment-tabs" role="tablist" aria-label="管理员功能切换">
        <button type="button" class="segment-tab" :class="{ active: activeTab === 'teachers' }" @click="activeTab = 'teachers'">教师</button>
        <button type="button" class="segment-tab" :class="{ active: activeTab === 'classes' }" @click="activeTab = 'classes'">班级</button>
        <button type="button" class="segment-tab" :class="{ active: activeTab === 'configs' }" @click="activeTab = 'configs'">配置</button>
      </div>
    </div>

    <div v-if="initError" class="notice-strip error" role="alert">{{ initError }}</div>

    <SkeletonBlock v-if="initialLoading" :rows="4" height="22px" />

    <template v-else>
      <section class="stats-quartet cols-3">
        <div class="stat-cell">
          <div class="stat-num">{{ teacherList.total || allTeachers.length }}</div>
          <div class="stat-label">教师账号数</div>
        </div>
        <div class="stat-cell">
          <div class="stat-num">{{ classes.length }}</div>
          <div class="stat-label">教学班级数</div>
        </div>
        <div class="stat-cell">
          <div class="stat-num">{{ configs.length }}</div>
          <div class="stat-label">系统配置项</div>
        </div>
      </section>

      <!-- TAB 1: TEACHERS -->
      <div v-if="activeTab === 'teachers'" class="admin-split">
        <form class="rule-box form-stack" @submit.prevent="handleCreateTeacher">
          <h3 class="section-title">创建教师账号</h3>

          <div class="field-group">
            <label class="field-label" for="adm-t-user">教师账号</label>
            <input id="adm-t-user" v-model="teacherForm.username" class="text-input" placeholder="4-64 位字母或数字" />
          </div>

          <div class="field-group">
            <label class="field-label" for="adm-t-nick">显示昵称</label>
            <input id="adm-t-nick" v-model="teacherForm.nickname" class="text-input" placeholder="例如 张老师" />
          </div>

          <div class="field-group">
            <label class="field-label" for="adm-t-pw">初始密码</label>
            <div class="input-with-toggle">
              <input
                id="adm-t-pw"
                v-model="teacherForm.password"
                :type="showTeacherPw ? 'text' : 'password'"
                class="text-input"
                placeholder="8-32 位，含字母与数字"
              />
              <button type="button" class="input-toggle-btn" @click="showTeacherPw = !showTeacherPw">
                <EyeOff v-if="showTeacherPw" class="icon-sm" />
                <Eye v-else class="icon-sm" />
              </button>
            </div>
          </div>

          <div v-if="teacherFormError" class="notice-strip error" role="alert">{{ teacherFormError }}</div>

          <button type="submit" class="pill-btn pill-primary" :disabled="creatingTeacher">
            {{ creatingTeacher ? '创建中...' : '创建教师' }}
          </button>
        </form>

        <section class="section-block">
          <h3 class="section-title">教师列表</h3>
          <form class="filter-bar" @submit.prevent="applyTeacherFilters">
            <input v-model="tFilters.keyword" class="text-input" placeholder="搜索账号或昵称..." />
            <select v-model="tFilters.status" class="select-input" aria-label="筛选教师状态">
              <option value="">全部状态</option>
              <option value="1">已启用</option>
              <option value="0">已禁用</option>
            </select>
            <button type="submit" class="pill-btn sm pill-primary" :disabled="teachersLoading">
              <Search class="icon-xs" />
              <span>查询</span>
            </button>
          </form>

          <DataTable :columns="teacherColumns" :rows="teacherList.records || []" empty-text="暂无教师账号">
            <template #cell-status="{ row }">
              <span class="status-tag">
                <span class="status-square" :class="row.status === 1 ? 'on' : 'off'"></span>
                {{ row.status === 1 ? '启用' : '禁用' }}
              </span>
            </template>
            <template #cell-actions="{ row }">
              <button type="button" class="pill-btn sm pill-outline" @click="askToggleTeacher(row)">
                {{ row.status === 1 ? '禁用' : '启用' }}
              </button>
            </template>
          </DataTable>

          <PaginationBar
            :total="teacherList.total || 0"
            :page-no="tPage.pageNo"
            :page-size="tPage.pageSize"
            :disabled="teachersLoading"
            unit-label="名教师"
            @change="handleTeacherPageChange"
          />
        </section>
      </div>

      <!-- TAB 2: CLASSES -->
      <div v-if="activeTab === 'classes'" class="admin-split">
        <form class="rule-box form-stack" @submit.prevent="handleCreateClass">
          <h3 class="section-title">创建班级</h3>

          <div class="field-group">
            <label class="field-label" for="adm-c-name">班级名称</label>
            <input id="adm-c-name" v-model="classForm.className" class="text-input" placeholder="例如 线性代数二班" />
          </div>

          <div class="field-group">
            <label class="field-label" for="adm-c-code">注册邀请码</label>
            <input id="adm-c-code" v-model="classForm.classCode" class="text-input" placeholder="例如 LA2026B" />
          </div>

          <div class="field-group">
            <label class="field-label" for="adm-c-teacher">负责教师</label>
            <select id="adm-c-teacher" v-model="classForm.teacherId" class="select-input">
              <option disabled value="">请选择负责教师</option>
              <option v-for="teacher in allTeachers" :key="teacher.id" :value="teacher.id">
                {{ teacher.nickname || teacher.username }} ({{ teacher.username }})
              </option>
            </select>
          </div>

          <div v-if="classFormError" class="notice-strip error" role="alert">{{ classFormError }}</div>

          <button type="submit" class="pill-btn pill-primary" :disabled="creatingClass">
            {{ creatingClass ? '创建中...' : '创建班级' }}
          </button>
        </form>

        <section class="section-block">
          <h3 class="section-title">班级列表</h3>
          <DataTable :columns="classColumns" :rows="classes" empty-text="暂无教学班级">
            <template #cell-classCode="{ row }">
              <span class="font-slab">{{ row.classCode }}</span>
            </template>
            <template #cell-status="{ row }">
              <span class="status-tag">
                <span class="status-square" :class="row.status === 1 ? 'on' : 'off'"></span>
                {{ row.status === 1 ? '启用' : '禁用' }}
              </span>
            </template>
            <template #cell-actions="{ row }">
              <div class="action-row">
                <button type="button" class="pill-btn sm pill-subtle" @click="openEditClass(row)">编辑</button>
                <button type="button" class="pill-btn sm pill-outline" @click="askToggleClass(row)">
                  {{ row.status === 1 ? '禁用' : '启用' }}
                </button>
              </div>
            </template>
          </DataTable>
        </section>
      </div>

      <!-- TAB 3: CONFIGS -->
      <section v-if="activeTab === 'configs'" class="section-block">
        <div class="section-head">
          <h3 class="section-title">计分与自适应选题配置</h3>
          <span class="caption-text">修改后立即刷新后端配置缓存</span>
        </div>

        <div class="hairline-list">
          <div v-for="item in configs" :key="item.id || item.configKey" class="hairline-row config-row">
            <div class="config-info">
              <div class="config-key font-slab">{{ item.configKey }}</div>
              <div class="caption-text">{{ configDescription(item) }}</div>
            </div>
            <div class="config-actions">
              <input
                v-model="configDrafts[item.configKey]"
                class="text-input config-input"
                :aria-label="item.configKey"
                @keyup.enter="saveConfig(item.configKey)"
              />
              <button
                type="button"
                class="pill-btn sm pill-primary"
                :disabled="savingConfigKey === item.configKey"
                @click="saveConfig(item.configKey)"
              >
                {{ savingConfigKey === item.configKey ? '保存中...' : '保存' }}
              </button>
            </div>
          </div>
        </div>
      </section>
    </template>

    <!-- Edit Class Modal -->
    <BaseModal :open="editClassModal.open" title="编辑班级信息" @close="editClassModal.open = false">
      <form class="form-stack" @submit.prevent="submitEditClass">
        <div class="field-group">
          <label class="field-label" for="edit-c-name">班级名称</label>
          <input id="edit-c-name" v-model="editClassModal.className" class="text-input" />
        </div>
        <div class="field-group">
          <label class="field-label" for="edit-c-teacher">负责教师</label>
          <select id="edit-c-teacher" v-model="editClassModal.teacherId" class="select-input">
            <option v-for="teacher in allTeachers" :key="teacher.id" :value="teacher.id">
              {{ teacher.nickname || teacher.username }}
            </option>
          </select>
        </div>
      </form>
      <template #footer>
        <button type="button" class="pill-btn sm pill-subtle" :disabled="editClassModal.submitting" @click="editClassModal.open = false">
          取消
        </button>
        <button type="button" class="pill-btn sm pill-primary" :disabled="editClassModal.submitting" @click="submitEditClass">
          {{ editClassModal.submitting ? '保存中...' : '保存修改' }}
        </button>
      </template>
    </BaseModal>

    <!-- Confirm Action Modal -->
    <BaseModal
      :open="confirmModal.open"
      :title="confirmModal.title"
      :subtitle="confirmModal.subtitle"
      @close="confirmModal.open = false"
    >
      <p class="muted-text">确认执行该状态变更操作吗？此变更将立即生效并记录审计日志。</p>
      <template #footer>
        <button type="button" class="pill-btn sm pill-subtle" :disabled="confirmModal.submitting" @click="confirmModal.open = false">
          取消
        </button>
        <button type="button" class="pill-btn sm pill-primary" :disabled="confirmModal.submitting" @click="executeConfirm">
          {{ confirmModal.submitting ? '处理中...' : '确认' }}
        </button>
      </template>
    </BaseModal>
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

.admin-split {
  display: grid;
  grid-template-columns: 320px minmax(0, 1fr);
  gap: 24px;
  align-items: start;
}

.config-info {
  display: grid;
  gap: 4px;
  min-width: 0;
}

.config-key {
  font-size: 14px;
  font-weight: 700;
  color: var(--ink);
}

.config-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
}

.config-input {
  width: 140px;
  min-height: 38px;
  padding: 6px 10px;
}

@media (max-width: 860px) {
  .admin-split {
    grid-template-columns: 1fr;
  }

  .config-actions {
    width: 100%;
  }

  .config-input {
    flex: 1;
  }
}
</style>
