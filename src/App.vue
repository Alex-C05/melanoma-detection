<template>
  <router-view />
  <!-- Global navigation loading bar -->
  <div v-if="loading" class="nav-bar"></div>
</template>

<script setup>
import { ref, watch } from 'vue'
import { useRoute } from 'vue-router'

const route = useRoute()
const loading = ref(false)

// Toggle loading bar on route changes
watch(() => route.path, () => {
  loading.value = true
  setTimeout(() => { loading.value = false }, 300)
})
</script>

<style>
/* global tweaks */
.nav-bar {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  height: 3px;
  background: linear-gradient(90deg, #2d9b8a, #4a6fa5, #2d9b8a);
  background-size: 200% 100%;
  animation: shimmer 1s linear infinite;
  z-index: 9999;
}
@keyframes shimmer {
  0% { background-position: 200% 0; }
  100% { background-position: -200% 0; }
}
</style>
