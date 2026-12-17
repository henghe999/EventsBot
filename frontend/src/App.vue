<script setup>
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import AppShell from './components/AppShell.vue'
import ToastHost from './components/ui/ToastHost.vue'
import { sessionState } from './store/session'

const route = useRoute()
const showShell = computed(() => !route.meta.guest && !route.meta.immersive && !!sessionState.token)
</script>

<template>
  <AppShell v-if="showShell" :user="sessionState.user">
    <router-view />
  </AppShell>
  <router-view v-else />
  <ToastHost />
</template>
