<script setup>
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import AppShell from './components/AppShell.vue'
import { sessionState } from './store/session'

const route = useRoute()
const showShell = computed(() => !route.meta.guest && !!sessionState.token)
</script>

<template>
  <AppShell v-if="showShell" :user="sessionState.user">
    <router-view />
  </AppShell>
  <router-view v-else />
</template>
