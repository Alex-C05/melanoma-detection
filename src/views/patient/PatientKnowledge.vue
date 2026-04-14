<template>
  <div class="view">
    <header class="head">
      <h2>知识科普</h2>
      <p class="muted">查看疾病知识普及内容（仅作健康教育，非诊疗意见）。</p>
    </header>

    <div class="toolbar card pad-sm">
      <input v-model="keyword" class="input" placeholder="搜索标题..." @keyup.enter="search" />
      <button type="button" class="btn btn-primary" @click="search">搜索</button>
      <button v-if="keyword" type="button" class="btn btn-ghost btn-sm" @click="clearSearch">清除</button>
    </div>

    <div class="list">
      <article
        v-for="a in articles"
        :key="a.id"
        class="card article"
        @click="open(a.id)"
      >
        <h3>{{ a.title }}</h3>
        <p class="muted meta">{{ a.author || '科普' }} · {{ formatTime(a.createTime) }}</p>
        <p class="excerpt">{{ excerpt(a.content) }}</p>
      </article>
      <div v-if="loading" class="loading-state">
        <div class="spinner"></div>
        <p class="muted">加载中...</p>
      </div>
      <div v-else-if="!articles.length && !loading" class="empty-state muted">
        <p>{{ keyword ? '未找到相关文章' : '暂无文章' }}</p>
      </div>
    </div>

    <div v-if="totalPages > 1 || articles.length" class="pagination">
      <button type="button" class="btn btn-ghost btn-sm" :disabled="page <= 1 || loading" @click="goPage(page - 1)">
        上一页
      </button>
      <span class="muted small">{{ page }} / {{ totalPages || 1 }}</span>
      <button type="button" class="btn btn-ghost btn-sm" :disabled="page >= totalPages || loading" @click="goPage(page + 1)">
        下一页
      </button>
    </div>

    <div v-if="detail" class="overlay" @click.self="detail = null">
      <div class="modal card">
        <button type="button" class="close btn btn-ghost" @click="detail = null">×</button>
        <h2>{{ detail.title }}</h2>
        <p class="muted meta">{{ detail.author }} · {{ formatTime(detail.createTime) }}</p>
        <div class="body">{{ detail.content }}</div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref, computed } from 'vue'
import * as api from '@/api/patient'

const keyword = ref('')
const articles = ref([])
const loading = ref(false)
const page = ref(1)
const pageSize = ref(10)
const total = ref(0)
const detail = ref(null)

const totalPages = computed(() => Math.ceil(total.value / pageSize.value) || 1)

async function load(p = 1) {
  page.value = p
  loading.value = true
  try {
    const result = await api.knowledgeList(p, pageSize.value, keyword.value || undefined)
    articles.value = result.records || []
    total.value = result.total || 0
  } finally {
    loading.value = false
  }
}

async function search() {
  await load(1)
}

async function goPage(p) {
  await load(p)
}

async function clearSearch() {
  keyword.value = ''
  await load(1)
}

async function open(id) {
  try {
    detail.value = await api.knowledgeDetail(id)
  } catch (e) {
    console.error(e)
  }
}

function excerpt(html) {
  if (!html) return ''
  const t = html.replace(/\s+/g, ' ').trim()
  return t.length > 120 ? t.slice(0, 120) + '…' : t
}

function formatTime(t) {
  if (!t) return ''
  return String(t).slice(0, 10)
}

onMounted(() => load(1))
</script>

<style scoped>
.view {
  max-width: 720px;
}
.head {
  margin-bottom: 1.25rem;
}
.pad-sm {
  padding: 1rem;
  display: flex;
  gap: 0.75rem;
  margin-bottom: 1rem;
}
.pad-sm .input {
  flex: 1;
}
.btn-sm {
  padding: 0.45rem 0.75rem;
  font-size: 0.85rem;
}
.list {
  display: flex;
  flex-direction: column;
  gap: 0.75rem;
  margin-bottom: 1rem;
}
.article {
  padding: 1.25rem;
  cursor: pointer;
  transition: box-shadow 0.15s;
}
.article:hover {
  box-shadow: 0 12px 40px rgba(22, 56, 52, 0.1);
}
.article h3 {
  font-size: 1.05rem;
  margin-bottom: 0.35rem;
}
.meta {
  font-size: 0.82rem;
  margin-bottom: 0.5rem;
}
.excerpt {
  margin: 0;
  font-size: 0.9rem;
  line-height: 1.55;
  color: var(--text-muted);
}
.loading-state, .empty-state {
  text-align: center;
  padding: 2rem 1rem;
}
.loading-state .spinner {
  width: 24px;
  height: 24px;
  border: 3px solid var(--border);
  border-top-color: var(--primary);
  border-radius: 50%;
  animation: spin 0.7s linear infinite;
  margin: 0 auto 0.75rem;
}
@keyframes spin {
  to { transform: rotate(360deg); }
}
.pagination {
  display: flex;
  justify-content: center;
  align-items: center;
  gap: 0.75rem;
  padding: 0.5rem 0;
}
.overlay {
  position: fixed;
  inset: 0;
  background: rgba(22, 56, 52, 0.35);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 1.5rem;
  z-index: 50;
}
.modal {
  position: relative;
  max-width: 560px;
  max-height: 85vh;
  overflow-y: auto;
  padding: 2rem 1.75rem;
  width: 100%;
}
.close {
  position: absolute;
  top: 0.75rem;
  right: 0.75rem;
  width: 36px;
  height: 36px;
  padding: 0;
  font-size: 1.25rem;
  line-height: 1;
}
.body {
  margin-top: 1rem;
  line-height: 1.75;
  white-space: pre-wrap;
}
</style>
