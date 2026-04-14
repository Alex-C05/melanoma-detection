<template>
  <div class="page">
    <div class="panel card">
      <header class="head">
        <h1>选择入口</h1>
        <p class="muted">请选择本次要进入的系统模块。</p>
      </header>

      <div class="grid">
        <button
          v-for="item in entries"
          :key="item.to"
          type="button"
          class="entry card"
          @click="go(item.to)"
        >
          <h3>{{ item.title }}</h3>
          <p class="muted">{{ item.desc }}</p>
        </button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import { getUser, isAdminRole, isDoctorRole, isPatientRole } from '@/stores/session'

const router = useRouter()

const entries = computed(() => {
  const user = getUser()
  const role = user?.userRole
  const list = []

  if (isPatientRole(role)) {
    list.push({
      to: '/patient',
      title: '进入患者端',
      desc: '病灶检测、医疗咨询、病历档案、知识科普、问题上报',
    })
  }

  if (isDoctorRole(role)) {
    list.push({
      to: '/doctor',
      title: '进入医生端',
      desc: '患者沟通、问题反馈处理、档案管理',
    })
  }

  if (isAdminRole(role)) {
    list.push({
      to: '/doctor/admin',
      title: '进入系统管理',
      desc: '用户状态管理与系统统计',
    })
  }

  return list
})

function go(to) {
  router.replace(to)
}
</script>

<style scoped>
.page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 2rem;
}
.panel {
  width: 100%;
  max-width: 760px;
  padding: 2rem;
}
.head {
  margin-bottom: 1.25rem;
}
.grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 0.85rem;
}
.entry {
  text-align: left;
  border: 1px solid var(--border);
  box-shadow: none;
  padding: 1.15rem;
  cursor: pointer;
  background: #fafcfb;
}
.entry:hover {
  border-color: var(--primary);
  background: var(--primary-soft);
}
.entry h3 {
  margin-bottom: 0.35rem;
}
.entry p {
  margin: 0;
  line-height: 1.5;
}
@media (max-width: 720px) {
  .grid {
    grid-template-columns: 1fr;
  }
}
</style>
