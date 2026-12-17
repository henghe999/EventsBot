<script setup>
import { onMounted, reactive, ref } from 'vue'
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
import StatCard from '../../components/StatCard.vue'
import { formatScore } from '../../utils/format'

const activeTab = ref('teachers')
const teacherPage = ref({ records: [] })
const classes = ref([])
const configs = ref([])
const configDrafts = reactive({})
const message = ref('')
const errorMessage = ref('')

const teacherForm = reactive({
  username: '',
  password: '',
  nickname: '',
})

const classForm = reactive({
  className: '',
  classCode: '',
  teacherId: '',
})

const teacherColumns = [
  { key: 'username', label: '用户名' },
  { key: 'nickname', label: '昵称' },
  { key: 'status', label: '状态' },
  { key: 'actions', label: '操作' },
]

const classColumns = [
  { key: 'className', label: '班级名称' },
  { key: 'classCode', label: '邀请码' },
  { key: 'teacherNickname', label: '负责教师' },
  { key: 'status', label: '状态' },
  { key: 'actions', label: '操作' },
]

async function loadAll() {
  teacherPage.value = await fetchTeachers({ pageNo: 1, pageSize: 50 })
  classes.value = (await fetchTeacherClasses()).classes || []
  configs.value = (await fetchConfigs()).configs || []
  configs.value.forEach((item) => {
    configDrafts[item.configKey] = item.configValue
  })
}

async function handleCreateTeacher() {
  try {
    await createTeacher(teacherForm)
    message.value = '教师账号已创建'
    teacherForm.username = ''
    teacherForm.nickname = ''
    await loadAll()
  } catch (error) {
    errorMessage.value = error.message || '创建教师失败'
  }
}

async function handleCreateClass() {
  try {
    await createClass({ ...classForm, teacherId: Number(classForm.teacherId) })
    message.value = '班级已创建'
    classForm.className = ''
    classForm.classCode = ''
    classForm.teacherId = ''
    await loadAll()
  } catch (error) {
    errorMessage.value = error.message || '创建班级失败'
  }
}

async function toggleTeacher(row) {
  const status = row.status === 1 ? 0 : 1
  await updateTeacherStatus(row.id, { status, reason: status === 0 ? '管理员禁用' : '管理员启用' })
  await loadAll()
}

async function toggleClass(row) {
  await updateClass(row.id, {
    className: row.className,
    teacherId: row.teacherId,
    status: row.status === 1 ? 0 : 1,
  })
  await loadAll()
}

async function saveConfig(key) {
  await updateConfig(key, { value: configDrafts[key] })
  message.value = `${key} 已更新`
  await loadAll()
}

onMounted(async () => {
  try {
    await loadAll()
  } catch (error) {
    errorMessage.value = error.message || '管理员后台初始化失败'
  }
})
</script>

<template>
  <div class="content-grid">
    <div class="panel surface">
      <div class="panel-head">
        <div>
          <div class="brand-tag">管理控制台</div>
          <div class="page-title">管理员后台</div>
          <div class="subtle">教师账号、班级与评分配置。</div>
        </div>
        <div class="tabs">
          <button class="tab-button" :class="{ active: activeTab === 'teachers' }" @click="activeTab = 'teachers'">教师</button>
          <button class="tab-button" :class="{ active: activeTab === 'classes' }" @click="activeTab = 'classes'">班级</button>
          <button class="tab-button" :class="{ active: activeTab === 'configs' }" @click="activeTab = 'configs'">配置</button>
        </div>
      </div>

      <div class="stats-grid">
        <StatCard title="教师账号数" :value="teacherPage.total || teacherPage.records?.length || 0" hint="可创建、禁用教师登录账号" />
        <StatCard title="班级数量" :value="classes.length" hint="班级邀请码用于学生注册绑定" />
        <StatCard title="配置项数量" :value="configs.length" hint="计分和选题参数可在此处维护" />
      </div>

      <div v-if="activeTab === 'teachers'" class="row-grid two" style="margin-top: 20px">
        <div class="surface panel">
          <div class="panel-title">创建教师账号</div>
          <div class="form-grid">
            <div class="field">
              <label>用户名</label>
              <input v-model="teacherForm.username" />
            </div>
            <div class="field">
              <label>昵称</label>
              <input v-model="teacherForm.nickname" />
            </div>
            <div class="field">
              <label>初始密码</label>
              <input v-model="teacherForm.password" />
            </div>
          </div>
          <div class="button-row" style="margin-top: 18px">
            <button class="button-primary" @click="handleCreateTeacher">创建教师</button>
          </div>
        </div>
        <div class="surface panel">
          <div class="panel-title">教师列表</div>
          <DataTable :columns="teacherColumns" :rows="teacherPage.records || []">
            <template #cell-status="{ row }">
              <span class="pill" :class="row.status === 1 ? 'brand' : 'danger'">
                {{ row.status === 1 ? '启用' : '禁用' }}
              </span>
            </template>
            <template #cell-actions="{ row }">
              <button class="button-ghost" @click="toggleTeacher(row)">
                {{ row.status === 1 ? '禁用' : '启用' }}
              </button>
            </template>
          </DataTable>
        </div>
      </div>

      <div v-if="activeTab === 'classes'" class="row-grid two" style="margin-top: 20px">
        <div class="surface panel">
          <div class="panel-title">创建班级</div>
          <div class="form-grid">
            <div class="field">
              <label>班级名称</label>
              <input v-model="classForm.className" />
            </div>
            <div class="field">
              <label>邀请码</label>
              <input v-model="classForm.classCode" />
            </div>
            <div class="field">
              <label>负责教师</label>
              <select v-model="classForm.teacherId">
                <option disabled value="">请选择教师</option>
                <option v-for="teacher in teacherPage.records || []" :key="teacher.id" :value="teacher.id">
                  {{ teacher.nickname || teacher.username }}
                </option>
              </select>
            </div>
          </div>
          <div class="button-row" style="margin-top: 18px">
            <button class="button-primary" @click="handleCreateClass">创建班级</button>
          </div>
        </div>
        <div class="surface panel">
          <div class="panel-title">班级列表</div>
          <DataTable :columns="classColumns" :rows="classes" empty-text="暂无班级">
            <template #cell-status="{ row }">
              <span class="pill" :class="row.status === 1 ? 'brand' : 'danger'">
                {{ row.status === 1 ? '启用' : '禁用' }}
              </span>
            </template>
            <template #cell-actions="{ row }">
              <button class="button-ghost" @click="toggleClass(row)">
                {{ row.status === 1 ? '禁用' : '启用' }}
              </button>
            </template>
          </DataTable>
        </div>
      </div>

      <div v-if="activeTab === 'configs'" class="row-grid" style="margin-top: 20px">
        <div v-for="item in configs" :key="item.id" class="surface panel">
          <div class="panel-head">
            <div>
              <div class="panel-title">{{ item.configKey }}</div>
              <div class="subtle">{{ item.description || '系统配置项' }}</div>
            </div>
            <div class="button-row">
              <input v-model="configDrafts[item.configKey]" style="min-width: 180px" />
              <button class="button-secondary" @click="saveConfig(item.configKey)">保存</button>
            </div>
          </div>
        </div>
      </div>

      <div v-if="message" class="message-bar success">{{ message }}</div>
      <div v-if="errorMessage" class="message-bar error">{{ errorMessage }}</div>
    </div>
  </div>
</template>
