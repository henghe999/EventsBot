<script setup>
import { computed } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { BookOpenCheck, GraduationCap, Home, LogOut, Settings, ShieldCheck, Trophy, UserRound } from '@lucide/vue'
import { logout } from '../api/auth'
import { clearSession } from '../store/session'
import { formatScore } from '../utils/format'
import MatrixMark from './MatrixMark.vue'

const props = defineProps({
  user: {
    type: Object,
    default: null,
  },
})

const route = useRoute()
const router = useRouter()

const ratingText = computed(() => {
  if (props.user?.rating === undefined || props.user?.rating === null) {
    return ''
  }
  return formatScore(props.user.rating)
})

const navigation = computed(() => {
  if (!props.user) {
    return []
  }
  const shared = [{ label: '排行榜', to: '/leaderboard', icon: Trophy }]
  if (props.user.role === 'STUDENT') {
    return [
      { label: '学生首页', to: '/student/home', icon: Home },
      { label: '账户设置', to: '/student/settings', icon: Settings },
      ...shared,
    ]
  }
  if (props.user.role === 'TEACHER') {
    return [
      { label: '教师后台', to: '/teacher/dashboard', icon: GraduationCap },
      ...shared,
    ]
  }
  return [
    { label: '管理员后台', to: '/admin/dashboard', icon: ShieldCheck },
    { label: '教师视角', to: '/teacher/dashboard', icon: BookOpenCheck },
    ...shared,
  ]
})

async function handleLogout() {
  try {
    await logout()
  } catch (error) {
    console.warn(error)
  } finally {
    clearSession()
    router.push('/login')
  }
}
</script>

<template>
  <div class="layout-grid">
    <aside class="sidebar">
      <div class="row-grid">
        <div class="sidebar-brand">
          <MatrixMark label="A" value="λ" />
          <h2>线性代数自适应刷题网站</h2>
        </div>

        <nav>
          <RouterLink
            v-for="item in navigation"
            :key="item.to"
            class="nav-link"
            :class="{ active: route.path === item.to }"
            :to="item.to"
          >
            <component :is="item.icon" class="icon-sm" />
            {{ item.label }}
          </RouterLink>
        </nav>
      </div>

      <div class="row-grid">
        <div class="surface panel sidebar-account">
          <div class="panel-title" style="color: rgba(255,255,255,0.66)">
            <UserRound class="icon-sm" />
            当前账户
          </div>
          <div style="margin-top: 10px; font-size: 18px; font-weight: 800">
            {{ user?.nickname || user?.username || '未命名账户' }}
          </div>
          <div class="subtle" style="margin-top: 6px; color: rgba(255,255,255,0.72)">
            {{ user?.role }}<span v-if="ratingText"> · Rating {{ ratingText }}</span>
          </div>
        </div>
        <button class="button-ghost sidebar-logout" @click="handleLogout">
          <LogOut class="icon-sm" />
          退出登录
        </button>
      </div>
    </aside>

    <main class="main-content">
      <div class="toolbar">
        <div class="toolbar-title">
          <div class="brand-tag">线性代数自适应刷题网站</div>
        </div>
      </div>
      <slot />
    </main>
  </div>
</template>
