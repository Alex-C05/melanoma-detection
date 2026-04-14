<template>
  <div class="view">
    <header class="head">
      <h2>系统管理</h2>
      <p class="muted">管理员面板：用户统计、账号管理与档案查阅。</p>
    </header>

    <!-- Tab 导航 -->
    <nav class="tabs">
      <button v-for="t in tabs" :key="t.id"
        class="tab-btn" :class="{ active: activeTab === t.id }"
        @click="switchTab(t.id)">
        {{ t.label }}
      </button>
    </nav>

    <!-- ===== 用户管理 ===== -->
    <section v-if="activeTab === 'users'">
      <div v-if="stats" class="stats">
        <div class="card stat">
          <span class="muted small">总用户</span>
          <strong>{{ stats.totalUser }}</strong>
        </div>
        <div class="card stat">
          <span class="muted small">患者</span>
          <strong>{{ stats.patientCount }}</strong>
        </div>
        <div class="card stat">
          <span class="muted small">医生</span>
          <strong>{{ stats.doctorCount }}</strong>
        </div>
      </div>

      <section class="card pad">
        <div class="toolbar">
          <h3>用户列表</h3>
          <div class="toolbar-right">
            <select v-model="roleFilter" class="input narrow" @change="loadUsers">
              <option value="">全部角色</option>
              <option value="ROLE_USER">患者</option>
              <option value="ROLE_DOCTOR">医生</option>
              <option value="ROLE_ADMIN">管理员</option>
            </select>
            <button type="button" class="btn btn-ghost btn-sm" :disabled="loadingUsers" @click="loadUsers">
              {{ loadingUsers ? '刷新中...' : '刷新' }}
            </button>
          </div>
        </div>

        <div v-if="loadingUsers" class="loading-state">
          <div class="spinner"></div>
          <p class="muted">加载中...</p>
        </div>

        <div v-else-if="!users.length" class="empty-state">
          <p class="muted">暂无用户数据</p>
        </div>

        <div v-else class="table-wrap">
          <table class="simple">
            <thead>
              <tr>
                <th>ID</th>
                <th>账号</th>
                <th>姓名</th>
                <th>角色</th>
                <th>状态</th>
                <th>操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="u in users" :key="u.id">
                <td>{{ u.id }}</td>
                <td>{{ u.userAccount }}</td>
                <td>{{ u.userName || '—' }}</td>
                <td>
                  <span class="role-tag" :class="getRoleTagClass(u.userRole)">
                    {{ formatRole(u.userRole) }}
                  </span>
                </td>
                <td>
                  <span class="status-tag" :class="u.userStatus === 1 ? 'active' : 'disabled'">
                    {{ u.userStatus === 1 ? '正常' : '禁用' }}
                  </span>
                </td>
                <td>
                  <button type="button" class="btn btn-ghost btn-sm"
                    :disabled="toggleing === u.id"
                    @click="toggle(u)">
                    {{ toggleing === u.id ? '处理中...' : (u.userStatus === 1 ? '禁用' : '启用') }}
                  </button>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </section>
    </section>

    <!-- ===== 档案管理 ===== -->
    <section v-if="activeTab === 'records'">
      <section class="card pad">
        <div class="toolbar">
          <h3>患者档案</h3>
          <div class="toolbar-right">
            <input v-model="searchUserId" class="input narrow" placeholder="患者用户 ID"
              @keyup.enter="loadRecords" />
            <button type="button" class="btn btn-ghost btn-sm" :disabled="loadingRecords" @click="loadRecords">
              {{ loadingRecords ? '加载中…' : '查询' }}
            </button>
          </div>
        </div>

        <div v-if="loadingRecords" class="loading-state">
          <div class="spinner"></div>
          <p class="muted">加载中…</p>
        </div>

        <div v-else-if="!records.length" class="empty-state">
          <p class="muted">{{ searchUserId ? '该患者暂无档案记录' : '暂无档案数据' }}</p>
        </div>

        <div v-else class="table-wrap">
          <table class="simple">
            <thead>
              <tr>
                <th>病历 ID</th>
                <th>患者</th>
                <th>检测时间</th>
                <th>AI 结果</th>
                <th>患者评价</th>
                <th>医生建议</th>
                <th>创建时间</th>
                <th>操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="r in records" :key="r.id">
                <td>{{ r.id }}</td>
                <td>{{ r.userName || '用户 ' + r.userId }}</td>
                <td>{{ formatTime(r.detectionCreateTime || r.createTime) }}</td>
                <td class="ai-result">{{ r.aiResult || '—' }}</td>
                <td>
                  <span v-if="r.hasFeedback === null || r.hasFeedback === undefined" class="vote-tag vote-none">— 未评价</span>
                  <span v-else-if="r.feedbackVote === 1" class="vote-tag vote-yes">✓ 准确</span>
                  <span v-else class="vote-tag vote-no">✗ 不准确</span>
                </td>
                <td class="clip" :title="r.doctorAdvice">{{ r.doctorAdvice || '—' }}</td>
                <td>{{ formatTime(r.createTime) }}</td>
                <td>
                  <button v-if="r.imageUrl" type="button" class="btn btn-ghost btn-sm" @click="viewImage(r)">图片</button>
                  <button type="button" class="btn btn-ghost btn-sm" @click="openTrend(r)">趋势</button>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </section>
    </section>

    <!-- ===== 反馈管理 ===== -->
    <section v-if="activeTab === 'feedback'">
      <section class="card pad">
        <div class="toolbar">
          <h3>患者反馈</h3>
          <button type="button" class="btn btn-ghost btn-sm" :disabled="loadingFeedback" @click="loadFeedback">
            {{ loadingFeedback ? '加载中…' : '刷新' }}
          </button>
        </div>

        <div v-if="loadingFeedback" class="loading-state">
          <div class="spinner"></div>
          <p class="muted">加载中…</p>
        </div>

        <div v-else-if="!feedbackList.length" class="empty-state">
          <p class="muted">暂无反馈记录</p>
        </div>

        <div v-else class="table-wrap">
          <table class="simple">
            <thead>
              <tr>
                <th>ID</th>
                <th>用户</th>
                <th>内容</th>
                <th>截图</th>
                <th>状态</th>
                <th>时间</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="f in feedbackList" :key="f.id">
                <td>{{ f.id }}</td>
                <td>{{ f.userId }}</td>
                <td class="clip" :title="f.content">{{ f.content }}</td>
                <td>
                  <button v-if="f.imageUrl" type="button" class="btn btn-ghost btn-sm" @click="viewFeedbackImg(f)">查看</button>
                  <span v-else class="muted">—</span>
                </td>
                <td>
                  <span class="tag" :class="f.status === 1 ? 'done' : 'pending'">
                    {{ f.status === 1 ? '已回复' : '待处理' }}
                  </span>
                </td>
                <td>{{ formatTime(f.createTime) }}</td>
              </tr>
            </tbody>
          </table>
        </div>
      </section>
    </section>

    <!-- 确认对话框 -->
    <div v-if="confirm" class="overlay" @click.self="confirm = null">
      <div class="modal card">
        <h3>确认操作</h3>
        <p>确定要{{ confirm.current === 1 ? '禁用' : '启用' }}用户 <strong>{{ confirm.account }}</strong> 吗？</p>
        <div class="modal-actions">
          <button type="button" class="btn btn-ghost" @click="confirm = null">取消</button>
          <button type="button" class="btn btn-primary danger-btn"
            :disabled="toggleing === confirm.id"
            @click="doToggle(confirm)">
            {{ confirm.current === 1 ? '禁用' : '启用' }}
          </button>
        </div>
      </div>
    </div>

    <!-- 图片查看弹窗 -->
    <div v-if="imgModal" class="overlay" @click.self="imgModal = null">
      <div class="modal card img-modal">
        <button type="button" class="close-btn" @click="imgModal = null">×</button>
        <h3>{{ imgModal.feedbackMode ? '用户截图 - 反馈' : '检测图片 - 病历' }} #{{ imgModal.id }}</h3>
        <img :src="resolveUploadUrl(imgModal.imageUrl)" class="full-img" alt="患者患处图片" />
        <p class="muted small img-meta">上传于 {{ formatTime(imgModal.detectionCreateTime || imgModal.createTime) }}</p>
      </div>
    </div>

    <TrendModal
      v-if="trendModal"
      :visible="!!trendModal"
      :userId="trendModal.userId"
      :userName="trendModal.userName"
      @close="trendModal = null"
    />
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import * as api from '@/api/doctor'
import { resolveUploadUrl } from '@/utils/uploadUrl'
import TrendModal from '@/components/doctor/TrendModal.vue'

const tabs = [
  { id: 'users', label: '用户管理' },
  { id: 'records', label: '档案管理' },
  { id: 'feedback', label: '反馈管理' },
]
const activeTab = ref('users')

const stats = ref(null)
const users = ref([])
const loadingUsers = ref(false)
const roleFilter = ref('')
const toggleing = ref(null)
const confirm = ref(null)

const records = ref([])
const loadingRecords = ref(false)
const searchUserId = ref('')
const imgModal = ref(null)
const trendModal = ref(null)
const feedbackList = ref([])
const loadingFeedback = ref(false)

function viewImage(r) {
  imgModal.value = { ...r, feedbackMode: false }
}

function openTrend(r) {
  trendModal.value = { userId: r.userId, userName: r.userName || ('用户 ' + r.userId) }
}

function switchTab(id) {
  activeTab.value = id
  if (id === 'users') loadStats()
  if (id === 'records' && !records.value.length) loadRecords()
  if (id === 'feedback') loadFeedback()
}

async function loadStats() {
  try {
    stats.value = await api.adminStatistics()
  } catch (e) {
    console.error(e)
  }
}

async function loadUsers() {
  loadingUsers.value = true
  try {
    const page = await api.adminUserList(1, 100, roleFilter.value || undefined)
    users.value = page.records || []
  } catch (e) {
    console.error(e)
  } finally {
    loadingUsers.value = false
  }
}

function toggle(u) {
  confirm.value = { id: u.id, account: u.userAccount, current: u.userStatus }
}

async function doToggle(item) {
  toggleing.value = item.id
  try {
    const next = item.current === 1 ? 0 : 1
    await api.adminUserStatus(item.id, next)
    confirm.value = null
    await loadUsers()
    await loadStats()
  } catch (e) {
    console.error(e)
  } finally {
    toggleing.value = null
  }
}

async function loadRecords() {
  loadingRecords.value = true
  try {
    const uid = searchUserId.value.trim() ? Number(searchUserId.value) : undefined
    const page = await api.doctorRecordList(1, 100, uid)
    records.value = page.records || []
  } catch (e) {
    console.error(e)
  } finally {
    loadingRecords.value = false
  }
}

async function loadFeedback() {
  loadingFeedback.value = true
  try {
    const page = await api.doctorFeedbackAll(1, 100)
    feedbackList.value = page.records || []
  } catch (e) {
    console.error(e)
  } finally {
    loadingFeedback.value = false
  }
}

function viewFeedbackImg(f) {
  imgModal.value = { ...f, feedbackMode: true }
}

function formatRole(role) {
  const map = {
    ROLE_USER: '患者',
    ROLE_DOCTOR: '医生',
    ROLE_ADMIN: '管理员',
  }
  return map[role] || role
}

function getRoleTagClass(role) {
  if (role === 'ROLE_ADMIN') return 'admin'
  if (role === 'ROLE_DOCTOR') return 'doctor'
  return 'patient'
}

function formatTime(t) {
  if (!t) return '—'
  return String(t).replace('T', ' ').slice(0, 16)
}

onMounted(() => {
  loadStats()
  loadUsers()
})
</script>

<style scoped>
.view {
  max-width: 1100px;
}
.head {
  margin-bottom: 1.25rem;
}
.tabs {
  display: flex;
  gap: 0;
  border-bottom: 2px solid var(--border, #e0e0e0);
  margin-bottom: 1.25rem;
}
.tab-btn {
  padding: 0.6rem 1.4rem;
  border: none;
  background: none;
  cursor: pointer;
  font-size: 0.9rem;
  color: #666;
  border-bottom: 2px solid transparent;
  margin-bottom: -2px;
  transition: color 0.2s;
}
.tab-btn:hover {
  color: var(--primary, #4a6fa5);
}
.tab-btn.active {
  color: var(--primary, #4a6fa5);
  border-bottom-color: var(--primary, #4a6fa5);
  font-weight: 600;
}
.stats {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 1rem;
  margin-bottom: 1.25rem;
}
@media (max-width: 600px) {
  .stats {
    grid-template-columns: 1fr;
  }
}
.stat {
  padding: 1.25rem;
  display: flex;
  flex-direction: column;
  gap: 0.35rem;
}
.stat strong {
  font-size: 1.75rem;
  font-weight: 700;
  color: #4a6fa5;
}
.pad {
  padding: 1.5rem;
}
.toolbar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 1rem;
  flex-wrap: wrap;
  gap: 0.75rem;
}
.toolbar h3 {
  margin: 0;
}
.toolbar-right {
  display: flex;
  gap: 0.5rem;
  align-items: center;
}
.narrow {
  width: auto;
  min-width: 140px;
}
.btn-sm {
  padding: 0.3rem 0.55rem;
  font-size: 0.8rem;
}
.loading-state {
  text-align: center;
  padding: 2rem;
}
.spinner {
  width: 24px;
  height: 24px;
  border: 3px solid var(--border, #e0e0e0);
  border-top-color: var(--primary, #4a6fa5);
  border-radius: 50%;
  animation: spin 0.7s linear infinite;
  margin: 0 auto 0.75rem;
}
@keyframes spin {
  to { transform: rotate(360deg); }
}
.empty-state {
  text-align: center;
  padding: 2rem;
}
.role-tag {
  display: inline-block;
  padding: 0.15rem 0.45rem;
  border-radius: 4px;
  font-size: 0.75rem;
  font-weight: 500;
}
.role-tag.admin { background: #fff3e0; color: #e65100; }
.role-tag.doctor { background: #e3f2fd; color: #1565c0; }
.role-tag.patient { background: #e8f5e9; color: #2e7d32; }
.status-tag {
  display: inline-block;
  padding: 0.15rem 0.45rem;
  border-radius: 4px;
  font-size: 0.75rem;
  font-weight: 500;
}
.status-tag.active { background: #e8f5e9; color: #2e7d32; }
.status-tag.disabled { background: #ffebee; color: #c62828; }
.ai-result {
  color: #2c5aa0;
  font-weight: 500;
  white-space: nowrap;
}
.vote-tag {
  display: inline-block;
  padding: 0.15rem 0.5rem;
  border-radius: 4px;
  font-size: 0.78rem;
  font-weight: 500;
}
.vote-yes { background: #e8f5e9; color: #2e7d32; }
.vote-no  { background: #ffebee; color: #c62828; }
.vote-none { background: #f5f5f5; color: #9e9e9e; }
.clip {
  max-width: 200px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.overlay {
  position: fixed;
  inset: 0;
  background: rgba(22, 56, 52, 0.4);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 1rem;
  z-index: 50;
}
.modal {
  width: 100%;
  max-width: 380px;
  padding: 1.5rem;
}
.modal h3 { margin-top: 0; }
.modal p { margin: 0.75rem 0; line-height: 1.5; }
.modal-actions {
  display: flex;
  justify-content: flex-end;
  gap: 0.5rem;
  margin-top: 1rem;
}
.danger-btn { background: #c62828; }
.danger-btn:hover { background: #b71c1c; }

/* 图片弹窗 */
.img-modal { max-width: 640px; }
.full-img {
  width: 100%;
  max-height: 70vh;
  object-fit: contain;
  border-radius: var(--radius-sm);
  border: 1px solid var(--border);
  display: block;
  margin: 0.75rem 0;
}
.img-meta { text-align: center; }
.close-btn {
  position: absolute;
  top: 0.75rem;
  right: 0.75rem;
  background: none;
  border: none;
  font-size: 1.5rem;
  cursor: pointer;
  color: var(--text-muted);
  line-height: 1;
  width: 36px;
  height: 36px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
}
.close-btn:hover {
  background: var(--primary-soft);
  color: var(--primary);
}
</style>
