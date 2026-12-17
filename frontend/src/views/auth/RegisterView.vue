<script setup>
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import { Eye, EyeOff } from '@lucide/vue'
import { register } from '../../api/auth'
import TileMark from '../../components/TileMark.vue'
import { toast } from '../../store/toast'
import { formatTodayHeader } from '../../utils/format'
import { passwordRule, required, usernameRule } from '../../utils/validator'

const router = useRouter()
const form = ref({
  username: '',
  nickname: '',
  classCode: '',
  password: '',
})
const showPassword = ref(false)
const loading = ref(false)
const errorMessage = ref('')
const todayLabel = formatTodayHeader()

const pwChecks = computed(() => {
  const pw = String(form.value.password || '')
  return {
    len: pw.length >= 8 && pw.length <= 32,
    letter: /[A-Za-z]/.test(pw),
    digit: /\d/.test(pw),
  }
})

async function handleRegister() {
  if (loading.value) {
    return
  }
  errorMessage.value = ''
  try {
    required(form.value.username, '用户名')
    usernameRule(form.value.username)
    required(form.value.nickname, '昵称')
    required(form.value.classCode, '班级邀请码')
    passwordRule(form.value.password)

    loading.value = true
    const data = await register({
      username: form.value.username.trim(),
      nickname: form.value.nickname.trim(),
      classCode: form.value.classCode.trim(),
      password: form.value.password,
    })
    toast.success(`注册成功，初始 Rating 为 ${data.initialRating ?? 0}，请登录`)
    router.replace('/login')
  } catch (error) {
    errorMessage.value = error?.message || '注册失败，请检查填写内容'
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
        <span class="font-slab auth-edition">STUDENT REGISTER</span>
      </div>

      <div class="auth-welcome field-box">
        <TileMark :size="20" />
        <h1 class="auth-title">创建学生账号</h1>
        <p class="auth-lead">输入教师提供的班级邀请码完成绑定，注册后初始 Rating 为 0，可立即开始做题。</p>
      </div>

      <form class="form-stack" @submit.prevent="handleRegister">
        <div class="field-group">
          <label class="field-label" for="reg-username">学号 / 用户名</label>
          <input
            id="reg-username"
            v-model="form.username"
            class="text-input"
            autocomplete="username"
            placeholder="4-64 位字母、数字或下划线"
          />
        </div>

        <div class="field-group">
          <label class="field-label" for="reg-nickname">昵称</label>
          <input
            id="reg-nickname"
            v-model="form.nickname"
            class="text-input"
            placeholder="用于排行榜展示的昵称"
          />
        </div>

        <div class="field-group">
          <label class="field-label" for="reg-class">班级邀请码</label>
          <input
            id="reg-class"
            v-model="form.classCode"
            class="text-input"
            placeholder="例如 LA2026A"
          />
        </div>

        <div class="field-group">
          <label class="field-label" for="reg-password">登录密码</label>
          <div class="input-with-toggle">
            <input
              id="reg-password"
              v-model="form.password"
              :type="showPassword ? 'text' : 'password'"
              class="text-input"
              autocomplete="new-password"
              placeholder="8-32 位，同时包含字母和数字"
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
          <div class="pw-checklist">
            <span class="pw-rule">
              <span class="tile pw-dot" :class="pwChecks.len ? 'tile-green' : 'tile-empty'"></span>
              8–32 位
            </span>
            <span class="pw-rule">
              <span class="tile pw-dot" :class="pwChecks.letter ? 'tile-green' : 'tile-empty'"></span>
              含字母
            </span>
            <span class="pw-rule">
              <span class="tile pw-dot" :class="pwChecks.digit ? 'tile-green' : 'tile-empty'"></span>
              含数字
            </span>
          </div>
        </div>

        <div v-if="errorMessage" class="notice-strip error" role="alert">{{ errorMessage }}</div>

        <button type="submit" class="pill-btn lg pill-primary auth-submit" :disabled="loading">
          {{ loading ? '提交中...' : '提交注册' }}
        </button>
      </form>

      <div class="auth-footer">
        <span class="caption-text">已有账号？</span>
        <router-link class="auth-link" to="/login">← 返回登录</router-link>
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
  gap: 20px;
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
  gap: 10px;
  padding: 22px;
}

.auth-title {
  font-size: 24px;
  font-weight: 900;
  color: var(--ink);
}

.auth-lead {
  font-size: 13px;
  color: #3f4246;
}

.pw-checklist {
  display: flex;
  align-items: center;
  gap: 14px;
  flex-wrap: wrap;
  margin-top: 2px;
}

.pw-rule {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 12px;
  color: var(--ink-2);
}

.pw-dot {
  width: 9px;
  height: 9px;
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
