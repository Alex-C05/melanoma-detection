<template>
  <div class="view">
    <header class="head">
      <h2>患者沟通</h2>
      <p class="muted">查看待处理与进行中的咨询会话并回复患者。</p>
    </header>

    <div class="grid">
      <section class="card pad sessions">
        <div class="row">
          <h3>会话列表</h3>
          <span class="muted small count">{{ sessions.length }} 个会话</span>
        </div>
        <div v-if="loading && !sessions.length" class="muted small" style="padding:0.5rem 0">加载中...</div>
        <ul v-else class="session-list">
          <li
            v-for="s in sessions"
            :key="s.id"
            :class="['session-item', activeId === s.id && 'on']"
            @click="openSession(s.id)"
          >
            <div class="session-info">
              <span class="session-id">会话 #{{ s.id }}</span>
              <span class="session-time muted small">患者 ID: {{ s.patientId || '-' }}</span>
            </div>
            <span class="status-pill" :class="s.status === 1 ? 'done' : 'active'">
              {{ s.status === 1 ? '已结束' : '进行中' }}
            </span>
          </li>
        </ul>
        <p v-if="!loading && !sessions.length" class="muted small empty-hint">暂无会话</p>
      </section>

      <section class="card pad chat">
        <div class="chat-header">
          <h3 v-if="activeId">会话 #{{ activeId }}</h3>
          <h3 v-else class="muted">请选择左侧会话</h3>
        </div>
        <div ref="boxRef" class="messages">
          <div v-if="activeId && messageLoading" class="muted small" style="text-align:center;padding:1rem">加载消息中...</div>
          <div v-else-if="!messages.length && activeId" class="muted small empty-hint" style="text-align:center;padding:2rem">
            暂无消息
          </div>
          <template v-else>
            <div
              v-for="m in messages"
              :key="m.id"
              :class="['bubble', m.senderRole === 'DOCTOR' || m.senderRole === 'ROLE_DOCTOR' ? 'me' : 'them']"
            >
              <span class="who">{{ m.senderRole === 'DOCTOR' || m.senderRole === 'ROLE_DOCTOR' ? '我' : '患者' }}</span>
              <p class="msg">{{ m.content }}</p>
              <time class="muted tiny">{{ formatTime(m.createTime) }}</time>
            </div>
          </template>
        </div>
        <div v-if="activeId" class="composer">
          <textarea v-model="draft" class="textarea" rows="2" placeholder="回复患者..." @keydown.enter.exact.prevent="send" />
          <button type="button" class="btn btn-primary" :disabled="sending || !draft.trim()" @click="send">
            {{ sending ? '发送...' : '发送' }}
          </button>
        </div>
      </section>
    </div>
  </div>
</template>

<script setup>
import { nextTick, onMounted, onUnmounted, ref, watch } from 'vue'
import * as api from '@/api/doctor'

const sessions = ref([])
const activeId = ref(null)
const messages = ref([])
const draft = ref('')
const sending = ref(false)
const loading = ref(true)
const messageLoading = ref(false)
const boxRef = ref(null)
let pollTimer = null

async function loadSessions() {
  loading.value = true
  try {
    sessions.value = await api.doctorChatSessions()
  } catch {
    sessions.value = []
  } finally {
    loading.value = false
  }
}

async function openSession(id) {
  if (activeId.value === id) return
  activeId.value = id
  messageLoading.value = true
  messages.value = []
  try {
    messages.value = await api.doctorChatMessages(id)
  } catch {
    messages.value = []
  } finally {
    messageLoading.value = false
    await nextTick()
    scrollBottom()
  }
  startPolling()
}

async function send() {
  if (!activeId.value || !draft.value.trim()) return
  const content = draft.value.trim()
  draft.value = ''
  sending.value = true
  try {
    await api.doctorChatReply({ sessionId: activeId.value, content })
    messages.value = await api.doctorChatMessages(activeId.value)
    await nextTick()
    scrollBottom()
  } catch (e) {
    console.error(e)
    draft.value = content
  } finally {
    sending.value = false
  }
}

function scrollBottom() {
  const el = boxRef.value
  if (el) el.scrollTop = el.scrollHeight
}

async function pollMessages() {
  if (!activeId.value) return
  try {
    messages.value = await api.doctorChatMessages(activeId.value)
    await nextTick()
    scrollBottom()
  } catch {
    // silent
  }
}

function startPolling() {
  stopPolling()
  pollTimer = setInterval(pollMessages, 5000)
}

function stopPolling() {
  if (pollTimer) {
    clearInterval(pollTimer)
    pollTimer = null
  }
}

function formatTime(t) {
  if (!t) return ''
  return String(t).replace('T', ' ').slice(11, 16)
}

watch(messages, () => nextTick(scrollBottom))

onMounted(async () => {
  await loadSessions()
  if (sessions.value.length) await openSession(sessions.value[0].id)
})

onUnmounted(() => stopPolling())
</script>

<style scoped>
.view {
  max-width: 1000px;
}
.head {
  margin-bottom: 1.25rem;
}
.grid {
  display: grid;
  grid-template-columns: 280px 1fr;
  gap: 1rem;
}
@media (max-width: 720px) {
  .grid {
    grid-template-columns: 1fr;
  }
}
.pad {
  padding: 1.25rem;
}
.row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 1rem;
}
.row h3 {
  margin: 0;
}
.count {
  font-size: 0.78rem;
}
.session-list {
  list-style: none;
  margin: 0;
  padding: 0;
}
.session-item {
  padding: 0.65rem 0.75rem;
  border-radius: var(--radius-sm);
  cursor: pointer;
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 0.5rem;
  margin-bottom: 0.35rem;
  font-size: 0.88rem;
  transition: background 0.12s;
}
.session-item:hover {
  background: #e8eef6;
}
.session-item.on {
  background: #4a6fa5;
  color: #fff;
}
.session-item.on .muted {
  color: rgba(255,255,255,0.8);
}
.session-info {
  display: flex;
  flex-direction: column;
  gap: 0.1rem;
  min-width: 0;
}
.session-time {
  font-size: 0.72rem;
}
.status-pill {
  display: inline-block;
  padding: 0.15rem 0.45rem;
  border-radius: 10px;
  font-size: 0.7rem;
  font-weight: 500;
  flex-shrink: 0;
}
.status-pill.active {
  background: #e8f5e9;
  color: #2e7d32;
}
.status-pill.done {
  background: #e0e0e0;
  color: #757575;
}
.session-item.on .status-pill.active {
  background: rgba(255,255,255,0.25);
  color: #fff;
}
.session-item.on .status-pill.done {
  background: rgba(255,255,255,0.15);
  color: rgba(255,255,255,0.8);
}
.empty-hint {
  padding: 1rem 0;
  font-size: 0.82rem;
}
.chat-header {
  margin-bottom: 0.75rem;
}
.chat h3 {
  margin: 0;
}
.messages {
  max-height: 400px;
  overflow-y: auto;
  padding: 0.5rem 0;
  display: flex;
  flex-direction: column;
  gap: 0.75rem;
  scroll-behavior: smooth;
}
.bubble {
  max-width: 82%;
  padding: 0.65rem 0.85rem;
  border-radius: 14px;
  font-size: 0.92rem;
}
.bubble.me {
  align-self: flex-end;
  background: #dce6f5;
  border: 1px solid #c5d4eb;
}
.bubble.them {
  align-self: flex-start;
  background: #f4f6f8;
  border: 1px solid #e0e0e0;
}
.bubble p {
  margin: 0.35rem 0 0;
  line-height: 1.55;
}
.who {
  font-size: 0.72rem;
  font-weight: 600;
  color: var(--text-muted);
}
.bubble.me .who {
  color: #4a6fa5;
}
.tiny {
  font-size: 0.7rem;
}
.composer {
  margin-top: 1rem;
  display: flex;
  gap: 0.75rem;
  align-items: flex-end;
}
.composer .textarea {
  flex: 1;
  min-height: 56px;
  resize: none;
}
</style>
