<template>
  <div class="page">
    <div class="panel card">
      <div class="brand">
        <div class="logo">◈</div>
        <h1>黑色素瘤检测平台</h1>
        <p class="muted">清新简洁的医患协同入口</p>
      </div>

      <div class="tabs">
        <button
          type="button"
          :class="['tab', mode === 'login' && 'active']"
          @click="mode = 'login'"
        >
          登录
        </button>
        <button
          type="button"
          :class="['tab', mode === 'register' && 'active']"
          @click="mode = 'register'"
        >
          注册
        </button>
      </div>

      <form class="form" @submit.prevent="submit">
        <div v-if="mode === 'register'" class="field">
          <label class="label">姓名</label>
          <input v-model="form.userName" class="input" placeholder="选填" />
        </div>
        <div class="field">
          <label class="label">账号</label>
          <input v-model="form.userAccount" class="input" required placeholder="手机号或用户名" />
        </div>
        <div class="field">
          <label class="label">密码</label>
          <input
            v-model="form.userPassword"
            type="password"
            class="input"
            required
            minlength="8"
            placeholder="至少 8 位"
          />
        </div>
        <p v-if="error" class="err">{{ error }}</p>
        <button type="submit" class="btn btn-primary full" :disabled="loading">
          {{ loading ? '请稍候…' : mode === 'login' ? '进入系统' : '创建账号' }}
        </button>
      </form>

      <p class="hint muted">
        测试：患者 <code>patient1</code> / 医生 <code>doctor1</code> / 管理员 <code>admin</code>，密码均为
        <code>password</code>
      </p>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import * as authApi from '@/api/auth'
import { setSession } from '@/stores/session'

const route = useRoute()
const router = useRouter()
const mode = ref('login')
const loading = ref(false)
const error = ref('')
const form = reactive({
  userName: '',
  userAccount: '',
  userPassword: '',
})

async function submit() {
  error.value = ''
  loading.value = true
  try {
    if (mode.value === 'login') {
      const user = await authApi.login({
        userAccount: form.userAccount,
        userPassword: form.userPassword,
      })
      setSession(user.token, user)
      const redir = route.query.redirect || '/role-select'
      router.replace(redir)
    } else {
      await authApi.register({
        userAccount: form.userAccount,
        userPassword: form.userPassword,
        userName: form.userName || undefined,
      })
      mode.value = 'login'
      error.value = ''
      alert('注册成功，请登录')
    }
  } catch (e) {
    error.value = e.message || '操作失败'
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 2rem;
  background:
    radial-gradient(ellipse 80% 60% at 20% 10%, rgba(45, 155, 138, 0.12), transparent),
    radial-gradient(ellipse 60% 50% at 90% 80%, rgba(45, 155, 138, 0.08), transparent),
    var(--bg);
}
.panel {
  width: 100%;
  max-width: 400px;
  padding: 2rem 2rem 1.5rem;
}
.brand {
  text-align: center;
  margin-bottom: 1.75rem;
}
.logo {
  width: 48px;
  height: 48px;
  margin: 0 auto 0.75rem;
  border-radius: 14px;
  background: var(--primary-soft);
  color: var(--primary);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 1.4rem;
}
.brand h1 {
  font-size: 1.35rem;
}
.tabs {
  display: flex;
  gap: 0.5rem;
  margin-bottom: 1.25rem;
  padding: 4px;
  background: #eef5f3;
  border-radius: var(--radius-sm);
}
.tab {
  flex: 1;
  padding: 0.5rem;
  border: none;
  border-radius: 8px;
  background: transparent;
  font-family: inherit;
  font-size: 0.9rem;
  cursor: pointer;
  color: var(--text-muted);
}
.tab.active {
  background: #fff;
  color: var(--text);
  font-weight: 600;
  box-shadow: 0 1px 4px rgba(0, 0, 0, 0.06);
}
.form .field {
  margin-bottom: 1rem;
}
.full {
  width: 100%;
  margin-top: 0.5rem;
}
.hint {
  margin-top: 1.25rem;
  font-size: 0.8rem;
  line-height: 1.5;
  text-align: center;
}
.hint code {
  background: var(--primary-soft);
  padding: 0.1em 0.35em;
  border-radius: 4px;
  font-size: 0.85em;
}
</style>
