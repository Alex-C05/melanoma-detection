<template>
  <div class="view">
    <header class="head">
      <h2>病历档案</h2>
      <p class="muted">查看与检测记录关联的病历条目及医生建议。</p>
    </header>

    <section class="card pad">
      <div class="toolbar">
        <div class="muted small">共 {{ records.length }} 条病历</div>
        <div class="toolbar-right">
          <button class="action-btn trend-btn" @click="$router.push('/patient/trend')" :disabled="records.length < 2">
            &#128202; 趋势分析
          </button>
          <button class="refresh-btn-sm" @click="load" :disabled="loading">
            <span :class="{ spinning: loading }">&#8635;</span> 刷新
          </button>
        </div>
      </div>

      <div v-if="loading" class="muted">加载中...</div>
      <div v-else class="records-grid">
        <div v-if="!records.length" class="muted empty">暂无病历</div>
        <div v-for="r in records" :key="r.id" class="record-card" @click="viewDetection(r.detectionId)">
          <div class="record-header">
            <span class="record-time">{{ formatTime(r.createTime) }}</span>
            <span v-if="r.doctorAdvice" class="advice-badge">有建议</span>
            <span v-else class="no-advice muted small">待建议</span>
          </div>
          <div class="record-body">
            <p class="detection-id muted small">检测 ID: {{ r.detectionId || '无关联' }}</p>
            <div class="advice-preview">
              <p v-if="r.doctorAdvice" class="advice-text">{{ r.doctorAdvice }}</p>
              <p v-else class="muted small">医生尚未填写建议</p>
            </div>
          </div>
        </div>
      </div>
    </section>

    <div v-if="detail" class="overlay" @click.self="detail = null">
      <div class="modal card">
        <button type="button" class="close-btn" @click="detail = null">&times;</button>
        <h3>检测详情</h3>
        <img v-if="detail.imageUrl" :src="detail.imageUrl" class="modal-img" alt="检测图片" />
        <div class="modal-result">
          <span class="tag" :class="detail.aiResult && detail.aiResult.includes('恶性') ? 'danger' : 'success'">
            {{ parseResult(detail.aiResult) }}
          </span>
          <span v-if="detail.aiResult" class="muted small">{{ parseConfidence(detail.aiResult) }}</span>
        </div>
        <div v-if="detail.doctorAdvice" class="doctor-advice">
          <h4>医生建议</h4>
          <p>{{ detail.doctorAdvice }}</p>
        </div>
        <p class="muted small">检测时间: {{ formatTime(detail.createTime) }}</p>

        <!-- 反馈入口 -->
        <div v-if="detail?.id" class="feedback-section">
          <p class="muted small" style="margin-bottom: 0.5rem">对本次检测结果是否满意？</p>
          <div class="feedback-btns">
            <button class="fb-btn fb-good" :class="{ active: feedbackVote === 1 }"
              :disabled="feedbacking" @click="submitFeedback(1)">
              <span class="fb-icon">&#10004;</span> 准确
            </button>
            <button class="fb-btn fb-bad" :class="{ active: feedbackVote === 0 }"
              :disabled="feedbacking" @click="submitFeedback(0)">
              <span class="fb-icon">&#10008;</span> 不准确
            </button>
          </div>
          <p v-if="feedbackVote !== null && feedbackVote !== undefined" class="feedback-done-msg">
            {{ feedbackVote === 1 ? '已标记准确，可随时改选另一侧' : '已标记不准确，可随时改选另一侧' }}
          </p>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import * as api from '@/api/patient'

const records = ref([])
const loading = ref(true)
const detail = ref(null)
const feedbackVote = ref(null)
const feedbacking = ref(false)

async function load() {
  loading.value = true
  try {
    const page = await api.medicalList(1, 50)
    records.value = page.records || []
  } catch (e) {
    console.error(e)
  } finally {
    loading.value = false
  }
}

async function viewDetection(detectionId) {
  if (!detectionId) return
  try {
    detail.value = await api.detectionDetail(detectionId)
    await checkFeedback(detectionId)
  } catch (e) {
    console.error(e)
  }
}

async function checkFeedback(detectionId) {
  try {
    const fb = await api.getDetectionFeedback(detectionId)
    feedbackVote.value = fb ? fb.vote : null
  } catch {
    feedbackVote.value = null
  }
}

async function submitFeedback(vote) {
  if (!detail.value?.id) return
  feedbacking.value = true
  try {
    await api.submitDetectionFeedback({ detectionId: detail.value.id, vote })
    feedbackVote.value = vote
  } catch (e) {
    alert(e.message || '提交失败')
  } finally {
    feedbacking.value = false
  }
}

function parseResult(aiResult) {
  if (!aiResult) return '未知'
  if (aiResult.includes('恶性')) return '恶性'
  if (aiResult.includes('良性')) return '良性'
  return aiResult
}

function parseConfidence(aiResult) {
  if (!aiResult) return ''
  let m = aiResult.match(/Confidence:\s*([\d.]+)\s*%/i)
  if (m) return '置信度 ' + m[1] + '%'
  m = aiResult.match(/\(([\d.]+)%\)/)
  return m ? '置信度 ' + m[1] + '%' : ''
}

function formatTime(t) {
  if (!t) return '—'
  return String(t).replace('T', ' ').slice(0, 16)
}

onMounted(load)
</script>

<style scoped>
.view {
  max-width: 900px;
}
.head {
  margin-bottom: 1.25rem;
}
.pad {
  padding: 1.5rem;
}
.empty {
  text-align: center;
  padding: 2rem;
}
.toolbar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 1rem;
}
.toolbar-right {
  display: flex;
  align-items: center;
  gap: 0.5rem;
}
.action-btn {
  padding: 0.4rem 0.85rem;
  border: 1.5px solid var(--primary);
  border-radius: var(--radius-sm);
  background: white;
  color: var(--primary);
  cursor: pointer;
  font-size: 0.85rem;
  font-family: inherit;
  transition: all 0.15s;
}
.action-btn:hover:not(:disabled) { background: var(--primary); color: white; }
.action-btn:disabled { opacity: 0.4; cursor: default; }
.refresh-btn-sm {
  display: flex; align-items: center; gap: 0.3rem;
  padding: 0.4rem 0.75rem; border: 1px solid var(--border);
  border-radius: var(--radius-sm); background: white;
  color: var(--text-muted); cursor: pointer; font-size: 0.85rem;
  font-family: inherit; transition: all 0.15s;
}
.refresh-btn-sm:hover:not(:disabled) { border-color: var(--primary); color: var(--primary); }
.refresh-btn-sm:disabled { opacity: 0.4; cursor: default; }
.spinning { display: inline-block; animation: spin 0.8s linear infinite; }
.records-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(280px, 1fr));
  gap: 1rem;
}
.record-card {
  border: 1px solid var(--border);
  border-radius: var(--radius);
  padding: 1rem;
  cursor: pointer;
  transition: box-shadow 0.15s, border-color 0.15s;
  background: #fafcfb;
}
.record-card:hover {
  box-shadow: 0 4px 16px rgba(22, 56, 52, 0.08);
  border-color: var(--primary);
}
.record-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 0.75rem;
}
.record-time {
  font-size: 0.85rem;
  font-weight: 500;
}
.advice-badge {
  display: inline-block;
  padding: 0.15rem 0.45rem;
  border-radius: 10px;
  font-size: 0.72rem;
  font-weight: 500;
  background: #e8f5e9;
  color: #2e7d32;
}
.no-advice {
  font-size: 0.72rem;
}
.detection-id {
  margin: 0 0 0.5rem;
}
.advice-preview {
  background: var(--primary-soft);
  border-radius: var(--radius-sm);
  padding: 0.65rem;
  min-height: 60px;
}
.advice-text {
  margin: 0;
  font-size: 0.88rem;
  line-height: 1.5;
  color: var(--text);
  overflow: hidden;
  display: -webkit-box;
  -webkit-line-clamp: 3;
  -webkit-box-orient: vertical;
}
.overlay {
  position: fixed;
  inset: 0;
  background: rgba(22, 56, 52, 0.4);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 1.5rem;
  z-index: 50;
}
.modal {
  position: relative;
  max-width: 480px;
  width: 100%;
  padding: 1.75rem;
  max-height: 90vh;
  overflow-y: auto;
}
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
.modal h3 {
  margin-top: 0;
  margin-bottom: 0.75rem;
}
.modal-img {
  width: 100%;
  max-height: 280px;
  object-fit: contain;
  border-radius: var(--radius-sm);
  margin-bottom: 1rem;
}
.modal-result {
  display: flex;
  align-items: center;
  gap: 0.75rem;
  margin-bottom: 1rem;
}
.tag.danger {
  background: #ffebee;
  color: #c62828;
}
.tag.success {
  background: #e8f5e9;
  color: #2e7d32;
}
.doctor-advice {
  background: var(--primary-soft);
  border-radius: var(--radius-sm);
  padding: 0.75rem;
  margin-bottom: 1rem;
}
.doctor-advice h4 {
  margin: 0 0 0.4rem;
  font-size: 0.85rem;
}
.doctor-advice p {
  margin: 0;
  font-size: 0.9rem;
  line-height: 1.5;
}

/* ===== 检测结果反馈 ===== */
.feedback-section {
  margin-top: 1rem;
  padding-top: 1rem;
  border-top: 1px dashed var(--border);
}
.feedback-btns {
  display: flex;
  gap: 0.75rem;
}
.fb-btn {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 0.4rem;
  padding: 0.5rem;
  border: 1.5px solid var(--border);
  border-radius: var(--radius-sm);
  background: white;
  cursor: pointer;
  font-size: 0.9rem;
  font-family: inherit;
  transition: border-color 0.15s, background 0.15s, color 0.15s;
}
.fb-btn:hover:not(:disabled) {
  border-color: var(--primary);
  color: var(--primary);
}
.fb-btn:disabled { cursor: default; }
.fb-btn.active { font-weight: 600; }
.fb-good.active { border-color: #4caf50; background: #e8f5e9; color: #2e7d32; }
.fb-bad.active { border-color: #f44336; background: #ffebee; color: #c62828; }
.fb-icon { font-size: 1rem; line-height: 1; }
.feedback-done-msg {
  margin: 0.5rem 0 0;
  font-size: 0.82rem;
  color: var(--text-muted);
  text-align: center;
}
</style>
