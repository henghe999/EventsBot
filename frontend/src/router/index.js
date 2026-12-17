import { createRouter, createWebHistory } from 'vue-router'
import { fetchProfile } from '../api/auth'
import { clearSession, sessionState, setUser } from '../store/session'
import AdminDashboardView from '../views/admin/AdminDashboardView.vue'
import LoginView from '../views/auth/LoginView.vue'
import RegisterView from '../views/auth/RegisterView.vue'
import QuizResultView from '../views/quiz/QuizResultView.vue'
import QuizSessionView from '../views/quiz/QuizSessionView.vue'
import LeaderboardView from '../views/student/LeaderboardView.vue'
import StudentHomeView from '../views/student/StudentHomeView.vue'
import StudentSettingsView from '../views/student/StudentSettingsView.vue'
import TeacherDashboardView from '../views/teacher/TeacherDashboardView.vue'

const routes = [
  { path: '/', redirect: '/login' },
  { path: '/login', component: LoginView, meta: { guest: true } },
  { path: '/register', component: RegisterView, meta: { guest: true } },
  { path: '/student/home', component: StudentHomeView, meta: { roles: ['STUDENT'] } },
  { path: '/student/settings', component: StudentSettingsView, meta: { roles: ['STUDENT'] } },
  { path: '/leaderboard', component: LeaderboardView, meta: { roles: ['STUDENT', 'TEACHER', 'ADMIN'] } },
  { path: '/quiz/session/:id', component: QuizSessionView, meta: { roles: ['STUDENT'] } },
  { path: '/quiz/result/:id', component: QuizResultView, meta: { roles: ['STUDENT'] } },
  { path: '/teacher/dashboard', component: TeacherDashboardView, meta: { roles: ['TEACHER', 'ADMIN'] } },
  { path: '/admin/dashboard', component: AdminDashboardView, meta: { roles: ['ADMIN'] } },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
})

router.beforeEach(async (to) => {
  if (sessionState.token && !sessionState.user) {
    try {
      const profile = await fetchProfile()
      setUser(profile)
    } catch (error) {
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
