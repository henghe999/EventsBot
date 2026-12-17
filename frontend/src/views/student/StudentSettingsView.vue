<script setup>
import { ref } from 'vue'
import { changePassword, fetchProfile } from '../../api/auth'
import { updateStudentSettings } from '../../api/student'
import { sessionState, setUser } from '../../store/session'
import { passwordRule, required } from '../../utils/validator'

const profileForm = ref({
  nickname: sessionState.user?.nickname || '',
  email: sessionState.user?.email || '',
})
const passwordForm = ref({
  oldPassword: '',
  newPassword: '',
})
const message = ref('')
const errorMessage = ref('')

async function saveProfile() {
  message.value = ''
  errorMessage.value = ''
  try {
    const data = await updateStudentSettings(profileForm.value)
    const latestProfile = await fetchProfile()
    setUser({ ...sessionState.user, ...latestProfile, ...data.profile })
    message.value = '账户设置已更新'
  } catch (error) {
    errorMessage.value = error.message || '保存失败'
  }
}

async function savePassword() {
  message.value = ''
  errorMessage.value = ''
  try {
    required(passwordForm.value.oldPassword, '旧密码')
    passwordRule(passwordForm.value.newPassword)
    await changePassword(passwordForm.value)
    passwordForm.value.oldPassword = ''
    passwordForm.value.newPassword = ''
    message.value = '密码已更新'
  } catch (error) {
    errorMessage.value = error.message || '修改密码失败'
  }
}
</script>

<template>
  <div class="content-grid">
    <div class="panel surface">
      <div class="panel-head">
        <div>
          <div class="brand-tag">账户参数</div>
          <div class="page-title">账户设置</div>
        </div>
      </div>

      <div class="row-grid two">
        <div class="surface panel">
          <div class="panel-title">基本资料</div>
          <div class="form-grid">
            <div class="field">
              <label>昵称</label>
              <input v-model="profileForm.nickname" />
            </div>
            <div class="field">
              <label>邮箱</label>
              <input v-model="profileForm.email" placeholder="可选" />
            </div>
          </div>
          <div class="button-row" style="margin-top: 18px">
            <button class="button-primary" @click="saveProfile">保存资料</button>
          </div>
        </div>

        <div class="surface panel">
          <div class="panel-title">修改密码</div>
          <div class="form-grid">
            <div class="field">
              <label>旧密码</label>
              <input v-model="passwordForm.oldPassword" type="password" />
            </div>
            <div class="field">
              <label>新密码</label>
              <input v-model="passwordForm.newPassword" type="password" placeholder="8-32 位，包含字母和数字" />
            </div>
          </div>
          <div class="button-row" style="margin-top: 18px">
            <button class="button-secondary" @click="savePassword">更新密码</button>
          </div>
        </div>
      </div>

      <div v-if="message" class="message-bar success">{{ message }}</div>
      <div v-if="errorMessage" class="message-bar error">{{ errorMessage }}</div>
    </div>
  </div>
</template>
