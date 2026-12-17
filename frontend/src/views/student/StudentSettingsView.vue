<script setup>
import { computed, ref } from 'vue'
import { Eye, EyeOff } from '@lucide/vue'
import { changePassword, fetchProfile } from '../../api/auth'
import { updateStudentSettings } from '../../api/student'
import { sessionState, setUser } from '../../store/session'
import { toast } from '../../store/toast'
import { formatScore, roleLabel } from '../../utils/format'
import { getRatingBand } from '../../utils/tier'
import { passwordRule, required } from '../../utils/validator'

const profileForm = ref({
  nickname: sessionState.user?.nickname || '',
  email: sessionState.user?.email || '',
})
const passwordForm = ref({
  oldPassword: '',
  newPassword: '',
})
const showOldPw = ref(false)
const showNewPw = ref(false)
const savingProfile = ref(false)
const savingPassword = ref(false)
const profileError = ref('')
const passwordError = ref('')

const currentBand = computed(() => getRatingBand(sessionState.user?.rating ?? 0))

async function handleSaveProfile() {
  if (savingProfile.value) return
  profileError.value = ''
  try {
    required(profileForm.value.nickname, '昵称')
    savingProfile.value = true
    const data = await updateStudentSettings({
      nickname: profileForm.value.nickname.trim(),
      email: profileForm.value.email.trim(),
    })
    const latestProfile = await fetchProfile()
    setUser({ ...sessionState.user, ...latestProfile, ...(data?.profile || {}) })
    toast.success('个人资料已更新')
  } catch (error) {
    profileError.value = error?.message || '保存资料失败'
  } finally {
    savingProfile.value = false
  }
}

async function handleSavePassword() {
  if (savingPassword.value) return
  passwordError.value = ''
  try {
    required(passwordForm.value.oldPassword, '旧密码')
    passwordRule(passwordForm.value.newPassword)
    savingPassword.value = true
    await changePassword(passwordForm.value)
    passwordForm.value.oldPassword = ''
    passwordForm.value.newPassword = ''
    toast.success('登录密码已更新')
  } catch (error) {
    passwordError.value = error?.message || '修改密码失败'
  } finally {
    savingPassword.value = false
  }
}
</script>

<template>
  <div class="page-stack">
    <div class="section-head" style="border-bottom: 1px solid var(--rule); padding-bottom: 12px">
      <div>
        <h2 class="page-heading">账户设置</h2>
        <p class="muted-text" style="margin-top: 4px">管理榜单展示昵称、联系邮箱与登录密码。</p>
      </div>
      <span class="band settings-band" :class="currentBand.bandClass">
        {{ currentBand.name }} · {{ formatScore(sessionState.user?.rating ?? 0) }}
      </span>
    </div>

    <div class="account-summary">
      <div class="summary-pair">
        <span class="caption-text">账号</span>
        <strong>{{ sessionState.user?.username || '–' }}</strong>
      </div>
      <div class="summary-pair">
        <span class="caption-text">身份</span>
        <strong>{{ roleLabel(sessionState.user?.role) }}</strong>
      </div>
      <div class="summary-pair">
        <span class="caption-text">所属班级</span>
        <strong>{{ sessionState.user?.className || '–' }}</strong>
      </div>
    </div>

    <div class="form-two-col">
      <form class="rule-box form-stack" @submit.prevent="handleSaveProfile">
        <h3 class="section-title">基本资料</h3>

        <div class="field-group">
          <label class="field-label" for="set-nickname">昵称</label>
          <input id="set-nickname" v-model="profileForm.nickname" class="text-input" placeholder="输入榜单展示昵称" />
        </div>

        <div class="field-group">
          <label class="field-label" for="set-email">邮箱（可选）</label>
          <input id="set-email" v-model="profileForm.email" type="email" class="text-input" placeholder="name@example.com" />
        </div>

        <div v-if="profileError" class="notice-strip error" role="alert">{{ profileError }}</div>

        <div class="action-row">
          <button type="submit" class="pill-btn pill-primary" :disabled="savingProfile">
            {{ savingProfile ? '保存中...' : '保存资料' }}
          </button>
        </div>
      </form>

      <form class="rule-box form-stack" @submit.prevent="handleSavePassword">
        <h3 class="section-title">修改密码</h3>

        <div class="field-group">
          <label class="field-label" for="set-old-pw">旧密码</label>
          <div class="input-with-toggle">
            <input
              id="set-old-pw"
              v-model="passwordForm.oldPassword"
              :type="showOldPw ? 'text' : 'password'"
              class="text-input"
              autocomplete="current-password"
              placeholder="输入当前密码"
            />
            <button type="button" class="input-toggle-btn" @click="showOldPw = !showOldPw">
              <EyeOff v-if="showOldPw" class="icon-sm" />
              <Eye v-else class="icon-sm" />
            </button>
          </div>
        </div>

        <div class="field-group">
          <label class="field-label" for="set-new-pw">新密码</label>
          <div class="input-with-toggle">
            <input
              id="set-new-pw"
              v-model="passwordForm.newPassword"
              :type="showNewPw ? 'text' : 'password'"
              class="text-input"
              autocomplete="new-password"
              placeholder="8-32 位，同时包含字母和数字"
            />
            <button type="button" class="input-toggle-btn" @click="showNewPw = !showNewPw">
              <EyeOff v-if="showNewPw" class="icon-sm" />
              <Eye v-else class="icon-sm" />
            </button>
          </div>
        </div>

        <div v-if="passwordError" class="notice-strip error" role="alert">{{ passwordError }}</div>

        <div class="action-row">
          <button type="submit" class="pill-btn pill-outline" :disabled="savingPassword">
            {{ savingPassword ? '更新中...' : '更新密码' }}
          </button>
        </div>
      </form>
    </div>
  </div>
</template>

<style scoped>
.settings-band {
  padding: 6px 14px;
  font-size: 13px;
  font-weight: 800;
}

.account-summary {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(160px, 1fr));
  gap: 14px;
  padding: 14px 0;
  border-bottom: 1px solid var(--rule);
}

.summary-pair {
  display: grid;
  gap: 4px;
}

.summary-pair strong {
  font-size: 15px;
  color: var(--ink);
}
</style>
