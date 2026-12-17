<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { register } from '../../api/auth'
import { passwordRule, required } from '../../utils/validator'

const router = useRouter()
const form = ref({
  username: '',
  password: '',
  nickname: '',
  classCode: '',
})
const loading = ref(false)
const message = ref('')
const errorMessage = ref('')

async function handleRegister() {
  message.value = ''
  errorMessage.value = ''
  try {
    required(form.value.username, '用户名')
    required(form.value.nickname, '昵称')
    required(form.value.classCode, '班级邀请码')
    passwordRule(form.value.password)
    loading.value = true
    const data = await register(form.value)
    message.value = `注册成功，初始 rating 为 ${data.initialRating}`
    setTimeout(() => router.push('/login'), 900)
  } catch (error) {
    errorMessage.value = error.message || '注册失败'
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="auth-shell">
    <div class="auth-card">
      <div class="brand-tag">学生自助注册</div>
      <h1>创建学生账号</h1>
      <div class="subtle">
        注册成功后会自动绑定班级并初始化 rating=0，随后可直接登录开始做题。
      </div>

      <div class="form-grid">
        <div class="field">
          <label>用户名</label>
          <input v-model="form.username" placeholder="4-64 位字母或数字" />
        </div>
        <div class="field">
          <label>昵称</label>
          <input v-model="form.nickname" placeholder="用于榜单展示的昵称" />
        </div>
        <div class="field">
          <label>班级邀请码</label>
          <input v-model="form.classCode" placeholder="例如 LA2026A" />
        </div>
        <div class="field">
          <label>密码</label>
          <input v-model="form.password" type="password" placeholder="8-32 位，包含字母和数字" />
        </div>
      </div>

      <div class="button-row" style="margin-top: 20px">
        <button class="button-primary" :disabled="loading" @click="handleRegister">
          {{ loading ? '提交中...' : '提交注册' }}
        </button>
      </div>

      <div v-if="message" class="message-bar success">{{ message }}</div>
      <div v-if="errorMessage" class="message-bar error">{{ errorMessage }}</div>

      <div class="auth-links">
        <span class="subtle">已有账号可直接登录。</span>
        <router-link class="link-button" to="/login">返回登录</router-link>
      </div>
    </div>
  </div>
</template>
