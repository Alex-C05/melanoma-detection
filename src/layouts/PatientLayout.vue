<template>
  <div class="layout">
    <aside class="side card">
      <div class="side-brand">
        <span class="logo">◈</span>
        <div>
          <strong>患者端</strong>
          <div class="muted small">{{ user?.userName || user?.userAccount }}</div>
        </div>
      </div>
      <nav class="nav">
        <router-link v-for="l in links" :key="l.to" :to="l.to" class="nav-item" active-class="active">
          {{ l.label }}
        </router-link>
      </nav>
      <button type="button" class="btn btn-ghost logout" @click="onLogout">退出登录</button>
    </aside>
    <main class="main">
      <router-view />
    </main>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import * as authApi from '@/api/auth'
import { clearSession, getUser } from '@/stores/session'

const router = useRouter()
const user = computed(() => getUser())

const links = [
  { to: '/patient/detection', label: '病灶检测' },
  { to: '/patient/chat', label: '医疗咨询' },
  { to: '/patient/knowledge', label: '知识科普' },
  { to: '/patient/feedback', label: '问题上报' },
  { to: '/patient/medical', label: '病历档案' },
  { to: '/patient/trend', label: '病情趋势' },
]

async function onLogout() {
  try {
    await authApi.logout()
  } catch {
    /* ignore */
  }
  clearSession()
  router.replace('/login')
}
</script>

<style scoped>
.layout {
  display: flex;
  min-height: 100vh;
  padding: 1.25rem;
  gap: 1.25rem;
}
.side {
  width: 220px;
  flex-shrink: 0;
  padding: 1.25rem;
  display: flex;
  flex-direction: column;
}
.side-brand {
  display: flex;
  gap: 0.75rem;
  align-items: center;
  margin-bottom: 1.5rem;
  padding-bottom: 1rem;
  border-bottom: 1px solid var(--border);
}
.logo {
  width: 40px;
  height: 40px;
  border-radius: 12px;
  background: var(--primary-soft);
  color: var(--primary);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 1.2rem;
}
.small {
  font-size: 0.78rem;
}
.nav {
  display: flex;
  flex-direction: column;
  gap: 0.35rem;
  flex: 1;
}
.nav-item {
  padding: 0.6rem 0.75rem;
  border-radius: var(--radius-sm);
  color: var(--text-muted);
  text-decoration: none;
  font-size: 0.92rem;
  transition: background 0.12s, color 0.12s;
}
.nav-item:hover {
  background: var(--primary-soft);
  color: var(--primary-dark);
  text-decoration: none;
}
.nav-item.active {
  background: var(--primary);
  color: #fff;
  font-weight: 500;
}
.logout {
  margin-top: 1rem;
  width: 100%;
}
.main {
  flex: 1;
  min-width: 0;
}
@media (max-width: 768px) {
  .layout {
    flex-direction: column;
  }
  .side {
    width: 100%;
  }
  .nav {
    flex-direction: row;
    flex-wrap: wrap;
  }
}
</style>
