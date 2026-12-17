<script setup>
import { computed, ref } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import {
  BookOpenCheck,
  GraduationCap,
  Home,
  LogOut,
  Settings,
  ShieldCheck,
  Trophy,
} from '@lucide/vue'
import { logout } from '../api/auth'
import { clearSession } from '../store/session'
import { toast } from '../store/toast'
import { formatScore, roleLabel } from '../utils/format'
import TileMark from './TileMark.vue'

const props = defineProps({
  user: {
    type: Object,
    default: null,
  },
})

const route = useRoute()
const router = useRouter()
const loggingOut = ref(false)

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
      { label: '首页', to: '/student/home', icon: Home },
      ...shared,
      { label: '账户设置', to: '/student/settings', icon: Settings },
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

const homeLink = computed(() => props.user?.defaultRoute || '/student/home')

async function handleLogout() {
  if (loggingOut.value) {
    return
  }
  loggingOut.value = true
  try {
    await logout()
  } catch (error) {
    console.warn(error)
  } finally {
    clearSession()
    loggingOut.value = false
    toast.info('已退出登录')
    router.replace('/login')
  }
}
</script>

<template>
  <div class="shell-root">
    <header class="masthead">
      <div class="masthead-inner">
        <div class="masthead-left">
          <RouterLink :to="homeLink" class="brand-link">
            <TileMark :size="15" />
            <h1 class="brand-title">线性代数自适应刷题网站</h1>
          </RouterLink>

          <nav class="desktop-nav" aria-label="主导航">
            <RouterLink
              v-for="item in navigation"
              :key="item.to"
              :to="item.to"
              class="desktop-nav-link"
              :class="{ active: route.path === item.to }"
            >
              {{ item.label }}
            </RouterLink>
          </nav>
        </div>

        <div class="masthead-right">
          <div class="account-meta">
            <span class="account-name">{{ user?.nickname || user?.username || '未命名账户' }}</span>
            <span class="account-sub tabular-nums">
              {{ roleLabel(user?.role) }}<template v-if="ratingText"> · Rating {{ ratingText }}</template>
            </span>
          </div>
          <button
            type="button"
            class="pill-btn sm pill-subtle logout-btn"
            :disabled="loggingOut"
            aria-label="退出登录"
            @click="handleLogout"
          >
            <LogOut class="icon-xs" />
            <span class="logout-label">退出</span>
          </button>
        </div>
      </div>
    </header>

    <main class="shell-main">
      <div class="shell-container">
        <slot />
      </div>
    </main>

    <nav class="mobile-tabbar" aria-label="移动端导航">
      <RouterLink
        v-for="item in navigation"
        :key="item.to"
        :to="item.to"
        class="mobile-tab"
        :class="{ active: route.path === item.to }"
      >
        <component :is="item.icon" class="icon-sm" />
        <span>{{ item.label }}</span>
      </RouterLink>
    </nav>
  </div>
</template>

<style scoped>
.shell-root {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  background: var(--paper);
}

.masthead {
  position: sticky;
  top: 0;
  z-index: 40;
  background: var(--paper);
  border-bottom: 2px solid var(--ink);
}

.masthead-inner {
  max-width: var(--container-max);
  margin: 0 auto;
  padding: 0 24px;
  min-height: 62px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.masthead-left {
  display: flex;
  align-items: center;
  gap: 28px;
  min-width: 0;
}

.brand-link {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}

.brand-title {
  font-size: 16px;
  font-weight: 900;
  letter-spacing: -0.02em;
  color: var(--ink);
  white-space: nowrap;
}

.desktop-nav {
  display: flex;
  align-items: center;
  gap: 20px;
}

.desktop-nav-link {
  position: relative;
  display: inline-flex;
  align-items: center;
  min-height: 60px;
  font-size: 14px;
  font-weight: 700;
  color: var(--ink-2);
  white-space: nowrap;
  border-bottom: 3px solid transparent;
  margin-bottom: -2px;
  transition: color 140ms ease, border-color 140ms ease;
}

.desktop-nav-link:hover {
  color: var(--ink);
}

.desktop-nav-link.active {
  color: var(--ink);
  border-bottom-color: var(--ink);
}

.masthead-right {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-shrink: 0;
}

.account-meta {
  display: grid;
  justify-items: end;
  line-height: 1.25;
}

.account-name {
  font-size: 13px;
  font-weight: 800;
  color: var(--ink);
  max-width: 140px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.account-sub {
  font-size: 12px;
  color: var(--ink-2);
  font-weight: 600;
}

.shell-main {
  flex: 1;
  width: 100%;
}

.shell-container {
  max-width: var(--container-max);
  margin: 0 auto;
  padding: 28px 24px 48px;
  min-width: 0;
}

.mobile-tabbar {
  display: none;
}

@media (max-width: 768px) {
  .masthead-inner {
    padding: 0 14px;
    min-height: 54px;
    gap: 10px;
  }

  .brand-title {
    font-size: 14px;
    max-width: 150px;
    overflow: hidden;
    text-overflow: ellipsis;
  }

  .desktop-nav {
    display: none;
  }

  .account-name {
    max-width: 96px;
    font-size: 12px;
  }

  .account-sub {
    font-size: 11px;
  }

  .logout-btn {
    padding: 0 11px;
    min-height: 34px;
  }

  .shell-container {
    padding: 18px 14px 86px;
  }

  .mobile-tabbar {
    position: fixed;
    left: 0;
    right: 0;
    bottom: 0;
    z-index: 40;
    display: grid;
    grid-auto-flow: column;
    grid-auto-columns: 1fr;
    background: var(--paper);
    border-top: 1px solid var(--rule);
    padding-bottom: env(safe-area-inset-bottom, 0px);
  }

  .mobile-tab {
    min-height: 56px;
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    gap: 3px;
    font-size: 11px;
    font-weight: 700;
    color: var(--ink-2);
    border-top: 2px solid transparent;
    margin-top: -1px;
  }

  .mobile-tab.active {
    color: var(--ink);
    border-top-color: var(--ink);
  }
}

@media (max-width: 400px) {
  .logout-label {
    display: none;
  }
}
</style>
