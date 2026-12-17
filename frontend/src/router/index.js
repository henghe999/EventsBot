import { createRouter, createWebHistory } from 'vue-router'
import { fetchProfile } from '../api/auth'
import { clearSession, sessionState, setUser } from '../store/session'
import { setUnauthorizedHandler } from '../utils/request'

const routes = [
  { path: '/', redirect: '/login' },
  {
    path: '/login',
    component: () => import('../views/auth/LoginView.vue'),
    meta: { guest: true },
  },
  {
    path: '/register',
    component: () => import('../views/auth/RegisterView.vue'),
    meta: { guest: true },
  },
  {
    path: '/student/home',
    component: () => import('../views/student/StudentHomeView.vue'),
    meta: { roles: ['STUDENT'] },
  },
  {
    path: '/student/settings',
    component: () => import('../views/student/StudentSettingsView.vue'),
    meta: { roles: ['STUDENT'] },
  },
  {
    path: '/leaderboard',
    component: () => import('../views/student/LeaderboardView.vue'),
    meta: { roles: ['STUDENT', 'TEACHER', 'ADMIN'] },
  },
  {
    path: '/quiz/session/:id',
    component: () => import('../views/quiz/QuizSessionView.vue'),
    meta: { roles: ['STUDENT'], immersive: true },
  },
  {
    path: '/quiz/result/:id',
    component: () => import('../views/quiz/QuizResultView.vue'),
    meta: { roles: ['STUDENT'] },
  },
  {
    path: '/teacher/dashboard',
    component: () => import('../views/teacher/TeacherDashboardView.vue'),
    meta: { roles: ['TEACHER', 'ADMIN'] },
  },
  {
    path: '/admin/dashboard',
    component: () => import('../views/admin/AdminDashboardView.vue'),
    meta: { roles: ['ADMIN'] },
  },
  {
    path: '/:pathMatch(.*)*',
    redirect: () => (sessionState.token ? sessionState.user?.defaultRoute || '/student/home' : '/login'),
  },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior() {
    return { top: 0 }
  },
})

setUnauthorizedHandler(() => {
  if (router.currentRoute.value.path !== '/login') {
    router.replace('/login')
  }
})

router.beforeEach(async (to) => {
  if (sessionState.token && !sessionState.user) {
    try {
      const profile = await fetchProfile()
      setUser(profile)
    } catch {
      clearSession()
    }
  }

  if (to.meta.guest) {
    if (sessionState.token && sessionState.user?.defaultRoute) {
      return sessionState.user.defaultRoute
    }
    return true
  }

  if (!sessionState.token) {
    return '/login'
  }

  if (to.meta.roles && !to.meta.roles.includes(sessionState.user?.role)) {
    return sessionState.user?.defaultRoute || '/login'
  }

  return true
})

export default router
