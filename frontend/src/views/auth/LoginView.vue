<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { login } from '../../api/auth'
import { setSession } from '../../store/session'
import { required } from '../../utils/validator'

const router = useRouter()
const form = ref({
  username: '',
  password: '',
})
const loading = ref(false)
const errorMessage = ref('')

async function handleLogin() {
  errorMessage.value = ''
  try {
    required(form.value.username, '用户名')
    required(form.value.password, '密码')
    loading.value = true
    const data = await login(form.value)
    setSession(data)
    router.push(data.defaultRoute)
  } catch (error) {
    errorMessage.value = error.message || '登录失败'
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="auth-shell">
    <div class="auth-card">
      <div class="brand-tag">学生 / 教师 / 管理员</div>
      <h1>线性代数自适应刷题网站</h1>

      <div class="form-grid">
        <div class="field">
          <label>用户名</label>
          <input v-model="form.username" placeholder="请输入学号" />
        </div>
        <div class="field">
          <label>密码</label>
          <input v-model="form.password" type="password" placeholder="输入登录密码" @keyup.enter="handleLogin" />
        </div>
      </div>

      <div class="button-row" style="margin-top: 20px">
        <button class="button-primary" :disabled="loading" @click="handleLogin">
          {{ loading ? '登录中...' : '登录系统' }}
        </button>
      </div>

      <div v-if="errorMessage" class="message-bar error">{{ errorMessage }}</div>

      <div class="auth-links">
        <router-link class="link-button" to="/register">前往注册</router-link>
      </div>
    </div>
  </div>
</template>
