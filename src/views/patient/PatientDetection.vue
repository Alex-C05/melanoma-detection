<template>
  <div class="view">
    <header class="head">
      <h2>病灶检测</h2>
      <p class="muted">上传患处照片，AI 模型给出分析结果（不能替代医生诊断，仅作辅助参考）。</p>
    </header>

    <section class="card upload-card">
      <label class="drop" :class="{ drag: dragging }" @dragover.prevent @drop.prevent="onDrop">
        <input type="file" accept="image/*" class="hidden" @change="onFile" />
        <div v-if="!preview" class="drop-inner">
          <span class="icon">+</span>
          <p class="drop-title">点击或拖拽上传图片</p>
          <p class="muted small">支持 JPG、PNG、WebP，单张不超过 15MB</p>
        </div>
        <img v-else :src="preview" alt="预览" class="preview" />
      </label>
      <div class="actions">
        <button type="button" class="btn btn-primary" :disabled="!file || loading" @click="runAnalyze">
          <span v-if="loading" class="spinner"></span>
          {{ loading ? '分析中...' : '开始分析' }}
        </button>
        <button type="button" class="btn btn-ghost" :disabled="!file && !result" @click="clearFile">清除</button>
      </div>
      <p v-if="error" class="err">{{ error }}</p>

      <!-- AI Analysis Result -->
      <div v-if="result" class="result">
        <div class="result-header">
          <span class="tag" :class="riskTagClass">{{ riskLabel }}</span>
          <span class="muted small">请求 ID: {{ result.requestId || '-' }}</span>
        </div>

        <div class="probability-section">
          <div class="prob-row">
            <span class="prob-label">
              <span class="prob-dot benign"></span>
              良性 (Benign)
            </span>
            <span class="prob-value">{{ formatProb(result.probBenign) }}</span>
          </div>
          <div class="prob-bar">
            <div class="prob-fill benign" :style="{ width: ((result.probBenign ?? 0) * 100) + '%' }"></div>
          </div>

          <div class="prob-row">
            <span class="prob-label">
              <span class="prob-dot malignant"></span>
              恶性 (Malignant)
            </span>
            <span class="prob-value">{{ formatProb(result.probMalignant) }}</span>
          </div>
          <div class="prob-bar">
            <div class="prob-fill malignant" :style="{ width: ((result.probMalignant ?? 0) * 100) + '%' }"></div>
          </div>
        </div>

        <div class="confidence-row">
          <span class="muted small">置信度</span>
          <strong>{{ formatPercent(result.confidence) }}</strong>
        </div>

        <p class="result-summary">{{ resultSummaryText }}</p>

        <p v-if="result.imageUrl" class="muted small">已存档: {{ result.imageUrl }}</p>

        <div class="disclaimer">
          <p><strong>免责声明：</strong>本结果由 AI 模型辅助生成，不能替代专业医生的临床诊断。如有疑虑，请尽快就医。</p>
        </div>

        <!-- 用户反馈区（仅最新检测结果可反馈） -->
        <div v-if="result?.id" class="feedback-section">
          <p class="muted small" style="margin-bottom: 0.5rem">评价本次检测是否准确（可随时修改）</p>
          <div class="feedback-btns">
            <button class="fb-btn fb-good" :class="{ active: result.feedbackVote === 1 }"
              :disabled="feedbacking" @click="submitFeedback(1, result.id)">
              <span class="fb-icon">&#10004;</span> 准确
            </button>
            <button class="fb-btn fb-bad" :class="{ active: result.feedbackVote === 0 }"
              :disabled="feedbacking" @click="submitFeedback(0, result.id)">
              <span class="fb-icon">&#10008;</span> 不准确
            </button>
          </div>
          <p v-if="result.feedbackVote !== null && result.feedbackVote !== undefined" class="feedback-done-msg">
            {{ result.feedbackVote === 1 ? '已标记为准确，可点击另一侧修改' : '已标记为不准确，可点击另一侧修改' }}
          </p>
        </div>
      </div>
    </section>

    <section class="card history-card">
      <div class="history-header">
        <h3>历史记录</h3>
        <span class="muted small">{{ records.length }} 条记录</span>
      </div>

      <div v-if="loadList" class="loading-state">
        <div class="spinner large"></div>
        <p class="muted">加载中...</p>
      </div>

      <div v-else-if="!records.length" class="empty-state">
        <p class="muted">暂无检测记录</p>
        <p class="muted small">上传患处图片完成一次检测后，记录将显示在此处</p>
      </div>

      <div v-else class="table-wrap">
        <table class="simple">
          <thead>
            <tr>
              <th>图片</th>
              <th>时间</th>
              <th>结果</th>
              <th>置信度</th>
              <th>评价</th>
              <th>状态</th>
              <th>操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="r in records" :key="r.id">
              <td>
                <img v-if="r.imageUrl" :src="r.imageUrl" class="thumb" alt="检测图片" @error="(e) => e.target.style.display='none'" />
                <span v-else class="muted">-</span>
              </td>
              <td>{{ formatTime(r.createTime) }}</td>
              <td>
                <span class="tag" :class="parseRiskTag(r.aiResult)">{{ parseResult(r.aiResult) }}</span>
              </td>
              <td>{{ parseConfidence(r.aiResult) }}</td>
              <td class="fb-cell">
                <button type="button" class="btn-mini fb-mini-good" :class="{ on: r.feedbackVote === 1 }"
                  :disabled="feedbacking" @click.stop="submitRowFeedback(r, 1)">准</button>
                <button type="button" class="btn-mini fb-mini-bad" :class="{ on: r.feedbackVote === 0 }"
                  :disabled="feedbacking" @click.stop="submitRowFeedback(r, 0)">否</button>
              </td>
              <td>
                <span class="status-badge" :class="r.status === 1 ? 'done' : 'pending'">
                  {{ r.status === 1 ? '已诊断' : '待处理' }}
                </span>
              </td>
              <td>
                <button type="button" class="btn-link" @click="viewDetail(r)">查看</button>
              </td>
            </tr>
          </tbody>
        </table>
      </div>

      <div v-if="detailModal" class="overlay" @click.self="detailModal = null">
        <div class="modal card">
          <button type="button" class="close-btn" @click="detailModal = null">&times;</button>
          <h3>检测详情 #{{ detailModal.id }}</h3>
          <img v-if="detailModal.imageUrl" :src="detailModal.imageUrl" class="modal-img" alt="检测图片" />
          <div class="modal-result">
            <span class="tag" :class="parseRiskTag(detailModal.aiResult)">{{ parseResult(detailModal.aiResult) }}</span>
            <span class="muted">{{ parseConfidence(detailModal.aiResult) }}</span>
          </div>
          <div class="modal-advice">
            <h4>医生建议</h4>
            <p v-if="detailModal.doctorAdvice" class="advice-text">{{ detailModal.doctorAdvice }}</p>
            <p v-else class="muted">暂无医生建议</p>
          </div>
          <p class="muted small">检测时间: {{ formatTime(detailModal.createTime) }}</p>

          <!-- 详情页反馈 -->
          <div v-if="detailModal?.id" class="feedback-section">
            <p class="muted small" style="margin-bottom: 0.5rem">评价是否准确（可随时修改）</p>
            <div class="feedback-btns">
              <button class="fb-btn fb-good" :class="{ active: feedbackVote === 1 }"
                :disabled="feedbacking" @click="submitFeedback(1, detailModal.id)">
                <span class="fb-icon">&#10004;</span> 准确
              </button>
              <button class="fb-btn fb-bad" :class="{ active: feedbackVote === 0 }"
                :disabled="feedbacking" @click="submitFeedback(0, detailModal.id)">
                <span class="fb-icon">&#10008;</span> 不准确
              </button>
            </div>
            <p v-if="feedbackVote !== null && feedbackVote !== undefined" class="feedback-done-msg">
              {{ feedbackVote === 1 ? '已标记为准确，可点击另一侧修改' : '已标记为不准确，可点击另一侧修改' }}
            </p>
          </div>
        </div>
      </div>
    </section>
  </div>
</template>

<script setup>
import { onMounted, ref, computed } from 'vue'
import * as api from '@/api/patient'

const file = ref(null)
const preview = ref('')
const loading = ref(false)
const error = ref('')
const result = ref(null)
const records = ref([])
const loadList = ref(true)
const dragging = ref(false)
const detailModal = ref(null)
const feedbacking = ref(false)
const feedbackVote = ref(null)
const feedbackComment = ref('')

const riskLabel = computed(() => {
  if (!result.value) return ''
  if (result.value.classNameCn) return result.value.classNameCn
  if (result.value.className === 'malignant') return '恶性'
  if (result.value.className === 'benign') return '良性'
  const t = result.value.aiResult || ''
  if (t.includes('恶性')) return '恶性'
  if (t.includes('良性')) return '良性'
  return '未知'
})

const riskTagClass = computed(() => {
  if (!result.value) return ''
  if (result.value.className === 'malignant') return 'danger'
  if (result.value.className === 'benign') return 'success'
  const t = result.value.aiResult || ''
  if (t.includes('恶性')) return 'danger'
  if (t.includes('良性')) return 'success'
  return ''
})

const resultSummaryText = computed(() => {
  if (!result.value) return ''
  const cn = riskLabel.value
  const mal = result.value.className === 'malignant' || (result.value.aiResult || '').includes('恶性')
  return cn + ' — ' + (mal ? '存在恶性黑色素瘤风险' : '未检测到明显恶性特征')
})

function formatProb(p) {
  if (p === undefined || p === null) return '-'
  return (p * 100).toFixed(2) + '%'
}

function formatPercent(v) {
  if (v === undefined || v === null) return '-'
  return (v * 100).toFixed(2) + '%'
}

function parseResult(aiResult) {
  if (!aiResult) return '-'
  if (String(aiResult).includes('null')) return '未知'
  if (aiResult.includes('恶性')) return '恶性'
  if (aiResult.includes('良性')) return '良性'
  return aiResult
}

function parseRiskTag(aiResult) {
  if (!aiResult) return ''
  if (aiResult.includes('恶性')) return 'danger'
  if (aiResult.includes('良性')) return 'success'
  return ''
}

function parseConfidence(aiResult) {
  if (!aiResult) return '-'
  // 后端曾存为「(Confidence: 99.12%)」，现改为「(99.12%)」；两种都兼容
  let m = aiResult.match(/Confidence:\s*([\d.]+)\s*%/i)
  if (m) return m[1] + '%'
  m = aiResult.match(/\(([\d.]+)%\)/)
  return m ? m[1] + '%' : '-'
}

function onFile(e) {
  const f = e.target.files?.[0]
  setFile(f)
}

function onDrop(e) {
  dragging.value = false
  const f = e.dataTransfer.files?.[0]
  if (f?.type.startsWith('image/')) setFile(f)
}

function setFile(f) {
  clearFile()
  if (!f) return
  if (f.size > 15 * 1024 * 1024) {
    error.value = '文件过大，请选择不超过 15MB 的图片'
    return
  }
  file.value = f
  preview.value = URL.createObjectURL(f)
  error.value = ''
}

function clearFile() {
  file.value = null
  if (preview.value) URL.revokeObjectURL(preview.value)
  preview.value = ''
  result.value = null
  error.value = ''
}

function syncResultFromList() {
  if (!result.value?.id) return
  const row = records.value.find((x) => x.id === result.value.id)
  if (row) {
    result.value = { ...result.value, feedbackVote: row.feedbackVote }
  }
}

async function runAnalyze() {
  if (!file.value) return
  error.value = ''
  loading.value = true
  try {
    result.value = await api.analyzeImage(file.value)
    await loadHistory()
    syncResultFromList()
  } catch (e) {
    error.value = e.message || '分析失败，请重试'
  } finally {
    loading.value = false
  }
}

async function loadHistory() {
  loadList.value = true
  try {
    const page = await api.detectionHistory(1, 20)
    records.value = page.records || []
    syncResultFromList()
  } catch (e) {
    error.value = '加载历史记录失败'
  } finally {
    loadList.value = false
  }
}

async function viewDetail(r) {
  try {
    detailModal.value = await api.detectionDetail(r.id)
    // 查询该记录的反馈状态
    await checkFeedback(r.id)
  } catch (e) {
    error.value = '加载详情失败'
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

async function submitFeedback(vote, detectionId) {
  const id = detectionId ?? detailModal.value?.id ?? result.value?.id
  if (id == null) return
  feedbacking.value = true
  try {
    await api.submitDetectionFeedback({ detectionId: id, vote, comment: feedbackComment.value })
    feedbackVote.value = vote
    if (result.value?.id === id) {
      result.value = { ...result.value, feedbackVote: vote }
    }
    if (detailModal.value?.id === id) {
      detailModal.value = { ...detailModal.value, feedbackVote: vote }
    }
    await loadHistory()
  } catch (e) {
    alert(e.message || '提交反馈失败')
  } finally {
    feedbacking.value = false
  }
}

async function submitRowFeedback(r, vote) {
  feedbacking.value = true
  try {
    await api.submitDetectionFeedback({ detectionId: r.id, vote })
    r.feedbackVote = vote
    feedbackVote.value = vote
    if (detailModal.value?.id === r.id) {
      detailModal.value = { ...detailModal.value, feedbackVote: vote }
    }
    if (result.value?.id === r.id) {
      result.value = { ...result.value, feedbackVote: vote }
    }
    await loadHistory()
  } catch (e) {
    alert(e.message || '提交失败')
  } finally {
    feedbacking.value = false
  }
}

function formatTime(t) {
  if (!t) return '-'
  return String(t).replace('T', ' ').slice(0, 16)
}

onMounted(loadHistory)
</script>

<style scoped>
.view {
  max-width: 960px;
}
.head {
  margin-bottom: 1.25rem;
}
.upload-card {
  padding: 1.5rem;
  margin-bottom: 1.25rem;
}
.drop {
  display: block;
  border: 2px dashed var(--border);
  border-radius: var(--radius);
  min-height: 220px;
  cursor: pointer;
  overflow: hidden;
  background: #fafcfb;
  transition: border-color 0.15s, background 0.15s;
}
.drop:hover, .drop.drag {
  border-color: var(--primary);
  background: var(--primary-soft);
}
.hidden {
  display: none;
}
.drop-inner {
  padding: 3rem 1rem;
  text-align: center;
}
.icon {
  font-size: 2.5rem;
  color: var(--primary);
  line-height: 1;
  display: block;
  margin-bottom: 0.75rem;
}
.drop-title {
  font-size: 1rem;
  font-weight: 500;
  color: var(--text);
  margin: 0.5rem 0;
}
.small {
  font-size: 0.82rem;
}
.preview {
  width: 100%;
  max-height: 360px;
  object-fit: contain;
  display: block;
}
.actions {
  display: flex;
  gap: 0.75rem;
  margin-top: 1rem;
}
.result {
  margin-top: 1.5rem;
  padding-top: 1.25rem;
  border-top: 1px solid var(--border);
}
.result-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 1rem;
}
.probability-section {
  background: #f8faf9;
  border-radius: var(--radius-sm);
  padding: 1rem;
  margin-bottom: 0.75rem;
}
.prob-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 0.3rem;
}
.prob-label {
  display: flex;
  align-items: center;
  gap: 0.4rem;
  font-size: 0.88rem;
}
.prob-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
}
.prob-dot.benign { background: #4caf50; }
.prob-dot.malignant { background: #f44336; }
.prob-value {
  font-size: 0.88rem;
  font-weight: 600;
}
.prob-bar {
  height: 6px;
  background: #e8e8e8;
  border-radius: 3px;
  margin-bottom: 0.75rem;
  overflow: hidden;
}
.prob-fill {
  height: 100%;
  border-radius: 3px;
  transition: width 0.5s ease;
}
.prob-fill.benign { background: #4caf50; }
.prob-fill.malignant { background: #f44336; }
.confidence-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 0.75rem;
}
.result-summary {
  margin: 0.75rem 0;
  font-size: 0.95rem;
  line-height: 1.6;
  color: var(--text);
}
.disclaimer {
  margin-top: 1rem;
  padding: 0.75rem;
  background: #fff8e1;
  border-radius: var(--radius-sm);
  border-left: 3px solid #ffc107;
}
.disclaimer p {
  margin: 0;
  font-size: 0.8rem;
  color: #856404;
  line-height: 1.5;
}
.tag.danger {
  background: #ffebee;
  color: #c62828;
}
.tag.success {
  background: #e8f5e9;
  color: #2e7d32;
}
.history-card {
  padding: 1.5rem;
}
.history-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 1rem;
}
.history-card h3 {
  margin: 0;
}
.loading-state, .empty-state {
  text-align: center;
  padding: 2.5rem 1rem;
}
.loading-state .spinner, .spinner.large {
  width: 28px;
  height: 28px;
  border: 3px solid var(--border);
  border-top-color: var(--primary);
  border-radius: 50%;
  animation: spin 0.7s linear infinite;
  margin: 0 auto 0.75rem;
}
.spinner {
  display: inline-block;
  width: 14px;
  height: 14px;
  border: 2px solid rgba(255,255,255,0.4);
  border-top-color: #fff;
  border-radius: 50%;
  animation: spin 0.7s linear infinite;
}
@keyframes spin {
  to { transform: rotate(360deg); }
}
.thumb {
  width: 48px;
  height: 48px;
  object-fit: cover;
  border-radius: 6px;
  border: 1px solid var(--border);
}
.status-badge {
  display: inline-block;
  padding: 0.15rem 0.45rem;
  border-radius: 4px;
  font-size: 0.75rem;
  font-weight: 500;
}
.status-badge.done {
  background: #e8f5e9;
  color: #2e7d32;
}
.status-badge.pending {
  background: #fff3e0;
  color: #e65100;
}
.btn-link {
  background: none;
  border: none;
  color: var(--primary);
  cursor: pointer;
  font-size: 0.85rem;
  padding: 0;
  font-family: inherit;
}
.btn-link:hover {
  text-decoration: underline;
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
.modal-img {
  width: 100%;
  max-height: 280px;
  object-fit: contain;
  border-radius: var(--radius-sm);
  margin: 0.75rem 0;
}
.modal-result {
  display: flex;
  align-items: center;
  gap: 0.75rem;
  margin: 0.75rem 0;
}
.modal-advice {
  background: var(--primary-soft);
  border-radius: var(--radius-sm);
  padding: 0.75rem;
  margin: 0.75rem 0;
}
.modal-advice h4 {
  margin: 0 0 0.4rem;
  font-size: 0.85rem;
}
.advice-text {
  margin: 0;
  font-size: 0.9rem;
  line-height: 1.5;
}
.err {
  color: var(--danger);
  font-size: 0.85rem;
  margin-top: 0.5rem;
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
.fb-btn:disabled {
  cursor: default;
}
.fb-btn.active {
  font-weight: 600;
}
.fb-good.active {
  border-color: #4caf50;
  background: #e8f5e9;
  color: #2e7d32;
}
.fb-bad.active {
  border-color: #f44336;
  background: #ffebee;
  color: #c62828;
}
.fb-icon {
  font-size: 1rem;
  line-height: 1;
}
.feedback-done-msg {
  margin: 0.5rem 0 0;
  font-size: 0.82rem;
  color: var(--text-muted);
  text-align: center;
}

.fb-cell {
  white-space: nowrap;
}
.btn-mini {
  padding: 0.2rem 0.45rem;
  margin-right: 0.25rem;
  font-size: 0.72rem;
  border-radius: 4px;
  border: 1px solid var(--border);
  background: #fff;
  cursor: pointer;
  font-family: inherit;
}
.btn-mini:disabled {
  opacity: 0.6;
  cursor: default;
}
.btn-mini.on.fb-mini-good {
  border-color: #4caf50;
  background: #e8f5e9;
  color: #2e7d32;
  font-weight: 600;
}
.btn-mini.on.fb-mini-bad {
  border-color: #f44336;
  background: #ffebee;
  color: #c62828;
  font-weight: 600;
}
</style>
