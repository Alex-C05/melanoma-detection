<template>
  <div class="view">
    <header class="head">
      <h2>档案管理</h2>
      <p class="muted">查看患者病历与检测记录，填写诊断建议（同步至检测记录）。</p>
    </header>

    <section class="card pad filter">
      <div class="row">
        <div class="field">
          <label class="label">患者用户 ID（留空查看全部）</label>
          <input v-model="userId" class="input" placeholder="例如 3" @keyup.enter="load" />
        </div>
        <div class="btn-wrap">
          <button type="button" class="btn btn-primary" @click="load">查询</button>
        </div>
      </div>
    </section>

    <section class="card pad">
      <h3>病历列表</h3>
      <div v-if="loading" class="muted center pad-msg">加载中…</div>
      <div v-else-if="!records.length" class="muted center pad-msg">暂无数据</div>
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
              <td>
                <button v-if="r.imageUrl" type="button" class="btn btn-ghost btn-sm" style="margin-right:0.3rem" @click="viewImage(r)">图片</button>
                <button type="button" class="btn btn-ghost btn-sm" style="margin-right:0.3rem" @click="openTrend(r)">趋势</button>
                <button type="button" class="btn btn-primary btn-sm" @click="openAdvice(r)">
                  {{ r.doctorAdvice ? '修改建议' : '写建议' }}
                </button>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>

    <div v-if="imgModal" class="overlay" @click.self="imgModal = null">
      <div class="modal card img-modal">
        <button type="button" class="close-btn" @click="imgModal = null">×</button>
        <h3>检测图片 - 病历 #{{ imgModal.id }}</h3>
        <img :src="resolveUploadUrl(imgModal.imageUrl)" class="full-img" alt="患者患处图片" />
        <p class="muted small img-meta">上传于 {{ formatTime(imgModal.detectionCreateTime || imgModal.createTime) }}</p>
      </div>
    </div>

    <div v-if="modal" class="overlay" @click.self="modal = null">
      <div class="modal card">
        <h3>病历 #{{ modal.id }} 医生建议</h3>
        <p v-if="modal.aiResult" class="ai-hint">检测结果：{{ modal.aiResult }}</p>
        <textarea v-model="adviceText" class="textarea" rows="5" placeholder="请输入临床建议…" />
        <div class="modal-actions">
          <button type="button" class="btn btn-ghost" @click="modal = null">取消</button>
          <button type="button" class="btn btn-primary" :disabled="!adviceText.trim() || saving" @click="saveAdvice">
            {{ saving ? '保存中…' : '保存' }}
          </button>
        </div>
        <p v-if="err" class="err">{{ err }}</p>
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
import { ref } from 'vue'
import * as api from '@/api/doctor'
import { resolveUploadUrl } from '@/utils/uploadUrl'
import TrendModal from '@/components/doctor/TrendModal.vue'

const userId = ref('')
const records = ref([])
const loading = ref(false)
const modal = ref(null)
const adviceText = ref('')
const saving = ref(false)
const err = ref('')

const imgModal = ref(null)
const trendModal = ref(null)

async function load() {
  loading.value = true
  err.value = ''
  try {
    const uid = userId.value.trim() ? Number(userId.value) : undefined
    const page = await api.doctorRecordList(1, 100, uid)
    records.value = page.records || []
  } catch (e) {
    err.value = e.message
  } finally {
    loading.value = false
  }
}

function viewImage(r) {
  imgModal.value = r
}

function openTrend(r) {
  trendModal.value = { userId: r.userId, userName: r.userName || ('用户 ' + r.userId) }
}

function openAdvice(r) {
  modal.value = r
  adviceText.value = r.doctorAdvice || ''
  err.value = ''
}

async function saveAdvice() {
  if (!modal.value || saving.value) return
  saving.value = true
  err.value = ''
  try {
    await api.doctorAddAdvice(modal.value.id, adviceText.value.trim())
    modal.value.doctorAdvice = adviceText.value.trim()
    modal.value = null
  } catch (e) {
    err.value = e.message
  } finally {
    saving.value = false
  }
}

function formatTime(t) {
  if (!t) return '—'
  return String(t).replace('T', ' ').slice(0, 16)
}

load()
</script>

<style scoped>
.view {
  max-width: 1100px;
}
.head {
  margin-bottom: 1.25rem;
}
.pad {
  padding: 1.5rem;
  margin-bottom: 1rem;
}
.pad-msg {
  text-align: center;
  padding: 1.5rem;
}
.center {
  text-align: center;
}
.filter .row {
  display: flex;
  align-items: flex-end;
  gap: 1rem;
}
.field {
  display: flex;
  flex-direction: column;
  gap: 0.3rem;
}
.field .input {
  max-width: 200px;
}
.btn-wrap {
  padding-bottom: 1px;
}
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
.vote-yes {
  background: #e8f5e9;
  color: #2e7d32;
}
.vote-no {
  background: #ffebee;
  color: #c62828;
}
.vote-none {
  background: #f5f5f5;
  color: #9e9e9e;
}
.clip {
  max-width: 200px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.btn-sm {
  padding: 0.35rem 0.65rem;
  font-size: 0.82rem;
}
.ai-hint {
  font-size: 0.85rem;
  color: #2c5aa0;
  background: #e8f0fb;
  border-radius: 4px;
  padding: 0.4rem 0.6rem;
  margin: 0 0 0.75rem;
}
.overlay {
  position: fixed;
  inset: 0;
  background: rgba(22, 56, 52, 0.35);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 1rem;
  z-index: 50;
}
.img-modal {
  max-width: 640px;
}
.full-img {
  width: 100%;
  max-height: 70vh;
  object-fit: contain;
  border-radius: var(--radius-sm);
  border: 1px solid var(--border);
  display: block;
  margin: 0.75rem 0;
}
.img-meta {
  text-align: center;
}
.modal {
  width: 100%;
  max-width: 520px;
  padding: 1.5rem;
}
.modal-actions {
  display: flex;
  justify-content: flex-end;
  gap: 0.5rem;
  margin-top: 1rem;
}
</style>
