<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { Eye, EyeOff } from '@lucide/vue'
import { login } from '../../api/auth'
import TileMark from '../../components/TileMark.vue'
import { setSession } from '../../store/session'
import { toast } from '../../store/toast'
import { formatTodayHeader } from '../../utils/format'
import { required } from '../../utils/validator'

const router = useRouter()
const form = ref({
  username: '',
  password: '',
})
const showPassword = ref(false)
const loading = ref(false)
const errorMessage = ref('')
const todayLabel = formatTodayHeader()

async function handleLogin() {
  if (loading.value) {
    return
  }
  errorMessage.value = ''
  try {
    required(form.value.username, '用户名')
    required(form.value.password, '密码')
    loading.value = true
    const data = await login({
      username: form.value.username.trim(),
      password: form.value.password,
    })
    setSession(data)
    toast.success(`欢迎回来，${data.user?.nickname || data.user?.username || ''}`)
    router.push(data.defaultRoute || '/student/home')
  } catch (error) {
    errorMessage.value = error?.message || '登录失败，请检查账号和密码'
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="auth-page">
    <div class="auth-frame">
      <div class="auth-masthead">
        <span class="caption-text">{{ todayLabel }}</span>
        <span class="font-slab auth-edition">LINEAR ALGEBRA</span>
      </div>

      <div class="auth-welcome field-box">
        <TileMark :size="24" />
        <h1 class="auth-title">线性代数自适应刷题网站</h1>
        <p class="auth-lead">每场 20 题，难度随作答实时校准。支持学生、教师与管理员统一登录。</p>
      </div>

      <form class="form-stack auth-form" @submit.prevent="handleLogin">
        <div class="field-group">
          <label class="field-label" for="login-username">账号</label>
          <input
            id="login-username"
            v-model="form.username"
            class="text-input"
            autocomplete="username"
            placeholder="请输入学号或教工账号"
          />
        </div>

        <div class="field-group">
          <label class="field-label" for="login-password">密码</label>
          <div class="input-with-toggle">
            <input
              id="login-password"
              v-model="form.password"
              :type="showPassword ? 'text' : 'password'"
              class="text-input"
              autocomplete="current-password"
              placeholder="输入登录密码"
            />
            <button
              type="button"
              class="input-toggle-btn"
              :aria-label="showPassword ? '隐藏密码' : '显示密码'"
              @click="showPassword = !showPassword"
            >
              <EyeOff v-if="showPassword" class="icon-sm" />
              <Eye v-else class="icon-sm" />
            </button>
          </div>
        </div>

        <div v-if="errorMessage" class="notice-strip error" role="alert">{{ errorMessage }}</div>

        <button type="submit" class="pill-btn lg pill-primary auth-submit" :disabled="loading">
          {{ loading ? '登录中...' : '登录系统' }}
        </button>
      </form>

      <div class="auth-footer">
        <span class="caption-text">还没有学生账号？</span>
        <router-link class="auth-link" to="/register">前往自助注册 →</router-link>
      </div>
    </div>
  </div>
</template>

<style scoped>
.auth-page {
  min-height: 100vh;
  display: grid;
  place-items: center;
  padding: 24px 16px;
  background: var(--paper);
}

.auth-frame {
  width: min(460px, 100%);
  display: grid;
  gap: 22px;
}

.auth-masthead {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  padding-bottom: 10px;
  border-bottom: 2px solid var(--ink);
}

.auth-edition {
  font-size: 12px;
  font-weight: 700;
  letter-spacing: 0.04em;
  color: var(--ink);
}

.auth-welcome {
  display: grid;
  justify-items: start;
  gap: 12px;
  padding: 24px;
}

.auth-title {
  font-size: clamp(22px, 4vw, 28px);
  font-weight: 900;
  line-height: 1.2;
  color: var(--ink);
}

.auth-lead {
  font-size: 14px;
  color: #3f4246;
  line-height: 1.55;
}

.auth-submit {
  width: 100%;
  margin-top: 4px;
}

.auth-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding-top: 14px;
  border-top: 1px solid var(--rule);
}

.auth-link {
  font-size: 13px;
  font-weight: 800;
  color: var(--ink);
}

.auth-link:hover {
  text-decoration: underline;
}
</style>
