<template>
  <div class="view">
    <header class="head">
      <h2>医疗咨询</h2>
      <p class="muted">与医生在线对话咨询，可在下方查看历史会话。</p>
    </header>

    <div class="grid">
      <section class="card pad sessions">
        <div class="row">
          <h3>会话</h3>
          <button type="button" class="btn btn-primary btn-sm" :disabled="creating" @click="newSession">
            {{ creating ? '创建中...' : '新咨询' }}
          </button>
        </div>
        <div v-if="sessionLoading && !sessions.length" class="muted small" style="padding: 0.5rem 0">加载中...</div>
        <ul v-else class="session-list">
          <li
            v-for="s in sessions"
            :key="s.id"
            :class="['session-item', activeId === s.id && 'on']"
            @click="openSession(s.id)"
          >
            <div class="session-info">
              <span class="session-id">#{{ s.id }}</span>
              <span class="session-time muted small">{{ formatDate(s.createTime) }}</span>
            </div>
            <span class="status-pill" :class="s.status === 1 ? 'done' : 'active'">
              {{ s.status === 1 ? '已结束' : '进行中' }}
            </span>
          </li>
        </ul>
        <p v-if="!sessionLoading && !sessions.length" class="muted small empty-hint">暂无会话，点击「新咨询」开始</p>
      </section>

      <section class="card pad chat">
        <div class="chat-header">
          <h3 v-if="activeId">会话 #{{ activeId }}</h3>
          <h3 v-else class="muted">请选择或新建会话</h3>
          <button v-if="activeId && activeSession?.status !== 1" type="button" class="btn btn-ghost btn-sm" :disabled="closing" @click="closeSession">
            {{ closing ? '关闭中...' : '结束会话' }}
          </button>
        </div>
        <div ref="boxRef" class="messages">
          <div v-if="activeId && messageLoading" class="muted small" style="text-align:center;padding:1rem">加载消息中...</div>
          <div v-else-if="!messages.length && activeId" class="muted small empty-hint" style="text-align:center;padding:2rem">
            暂无消息，请发送消息开始对话
          </div>
          <template v-else>
            <div
              v-for="m in messages"
              :key="m.id"
              :class="['bubble', m.senderRole === 'PATIENT' || m.senderRole === 'ROLE_USER' ? 'me' : 'them']"
            >
              <span class="who">{{ m.senderRole === 'PATIENT' || m.senderRole === 'ROLE_USER' ? '我' : '医生' }}</span>
              <p class="msg">{{ m.content }}</p>
              <time class="muted tiny">{{ formatTime(m.createTime) }}</time>
            </div>
          </template>
        </div>
        <div v-if="activeId && activeSession?.status !== 1" class="composer">
          <textarea v-model="draft" class="textarea" rows="2" placeholder="输入消息..." @keydown.enter.exact.prevent="send" />
          <button type="button" class="btn btn-primary" :disabled="sending || !draft.trim()" @click="send">
            {{ sending ? '发送...' : '发送' }}
          </button>
        </div>
        <div v-else-if="activeId && activeSession?.status === 1" class="session-closed-hint muted small">
          此会话已结束，无法发送新消息
        </div>
      </section>
    </div>
  </div>
</template>

<script setup>
import { nextTick, onMounted, onUnmounted, ref, watch, computed } from 'vue'
import * as api from '@/api/patient'

const sessions = ref([])
const activeId = ref(null)
const messages = ref([])
const draft = ref('')
const sending = ref(false)
const closing = ref(false)
const creating = ref(false)
const sessionLoading = ref(true)
const messageLoading = ref(false)
const boxRef = ref(null)
let pollTimer = null

const activeSession = computed(() => sessions.value.find(s => s.id === activeId.value))

async function loadSessions() {
  sessionLoading.value = true
  try {
    sessions.value = await api.chatSessions()
  } catch {
    sessions.value = []
  } finally {
    sessionLoading.value = false
  }
}

async function openSession(id) {
  if (activeId.value === id) return
  activeId.value = id
  messageLoading.value = true
  messages.value = []
  try {
    messages.value = await api.chatMessages(id)
  } catch {
    messages.value = []
  } finally {
    messageLoading.value = false
    await nextTick()
    scrollBottom()
  }
  startPolling()
}

async function newSession() {
  creating.value = true
  try {
    const firstMsg = draft.value.trim() || '您好，我想咨询皮肤问题。'
    await api.chatSend({ content: firstMsg, sessionId: null })
    draft.value = ''
    await loadSessions()
    const newest = sessions.value[0]
    if (newest) await openSession(newest.id)
  } catch (e) {
    console.error(e)
  } finally {
    creating.value = false
  }
}

async function closeSession() {
  if (!activeId.value) return
  closing.value = true
  try {
    await api.chatClose(activeId.value)
    await loadSessions()
  } catch (e) {
    console.error(e)
  } finally {
    closing.value = false
  }
}

async function send() {
  if (!activeId.value || !draft.value.trim()) return
  const content = draft.value.trim()
  draft.value = ''
  sending.value = true
  try {
    await api.chatSend({ sessionId: activeId.value, content })
    messages.value = await api.chatMessages(activeId.value)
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
    messages.value = await api.chatMessages(activeId.value)
    await nextTick()
    scrollBottom()
  } catch {
    // silent fail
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

function formatDate(t) {
  if (!t) return ''
  return String(t).replace('T', ' ').slice(5, 10)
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
  max-width: 960px;
}
.head {
  margin-bottom: 1.25rem;
}
.grid {
  display: grid;
  grid-template-columns: 240px 1fr;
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
.btn-sm {
  padding: 0.35rem 0.75rem;
  font-size: 0.85rem;
}
.session-list {
  list-style: none;
  margin: 0;
  padding: 0;
}
.session-item {
  padding: 0.6rem 0.65rem;
  border-radius: var(--radius-sm);
  cursor: pointer;
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 0.35rem;
  font-size: 0.88rem;
  border: 1px solid transparent;
  transition: background 0.12s, border-color 0.12s;
}
.session-item:hover {
  background: var(--primary-soft);
}
.session-item.on {
  background: var(--primary);
  color: #fff;
}
.session-item.on .muted {
  color: rgba(255,255,255,0.8);
}
.session-info {
  display: flex;
  flex-direction: column;
  gap: 0.1rem;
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
  text-align: center;
  font-size: 0.82rem;
}
.chat-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 0.75rem;
}
.chat h3 {
  margin: 0;
}
.messages {
  max-height: 380px;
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
  background: var(--primary-soft);
  border: 1px solid var(--border);
}
.bubble.them {
  align-self: flex-start;
  background: #f0f3f7;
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
  color: var(--primary-dark);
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
.session-closed-hint {
  margin-top: 0.75rem;
  text-align: center;
  padding: 0.75rem;
  background: #f5f5f5;
  border-radius: var(--radius-sm);
}
</style>
