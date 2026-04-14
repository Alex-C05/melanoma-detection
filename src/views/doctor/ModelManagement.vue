<template>
  <div class="view">
    <header class="head">
      <h2>模型管理</h2>
      <p class="muted">模型增量训练状态监控 · 手动/自动触发训练 · 训练记录与部署管理。</p>
    </header>

    <!-- Tab 导航 -->
    <nav class="tabs">
      <button v-for="t in tabs" :key="t.id"
        class="tab-btn" :class="{ active: activeTab === t.id }"
        @click="switchTab(t.id)">
        {{ t.label }}
      </button>
    </nav>

    <!-- ===== 模型状态概览 ===== -->
    <section v-if="activeTab === 'stats'">
      <section class="card pad">
        <div class="toolbar">
          <h3>模型状态</h3>
          <button type="button" class="btn btn-ghost btn-sm" :disabled="loading" @click="loadStatus">
            {{ loading ? '刷新中...' : '刷新' }}
          </button>
        </div>

        <div class="model-info">
          <div class="info-row">
            <span class="info-label">模型架构</span>
            <span class="info-value">{{ status.arch || 'resnet50' }}</span>
          </div>
          <div class="info-row">
            <span class="info-label">最新训练版本</span>
            <span class="info-value">{{ status.lastTrainedVersion || 0 }}</span>
          </div>
          <div class="info-row">
            <span class="info-label">自动触发阈值</span>
            <span class="info-value">{{ status.autoTriggerThreshold || 100 }} 条反馈</span>
          </div>
        </div>

        <!-- 反馈数据统计 -->
        <div class="feedback-stats">
          <div class="stat-card">
            <span class="stat-num">{{ status.totalFeedbackCount || 0 }}</span>
            <span class="stat-label">反馈总数</span>
          </div>
          <div class="stat-card">
            <span class="stat-num warning">{{ status.untrainedFeedbackCount || 0 }}</span>
            <span class="stat-label">待训练</span>
          </div>
          <div class="stat-card">
            <span class="stat-num success">{{ status.lastTrainedVersion || 0 }}</span>
            <span class="stat-label">已完成版本</span>
          </div>
        </div>

        <!-- 自动训练进度 -->
        <div class="progress-section">
          <div class="progress-header">
            <span class="progress-label">自动训练进度</span>
            <span class="progress-desc">
              达到 {{ status.autoTriggerThreshold }} 条反馈后自动触发训练
            </span>
          </div>
          <div class="progress-bar-wrap">
            <div class="progress-bar">
              <div class="progress-fill"
                :class="{ ready: status.canAutoTrigger }"
                :style="{ width: progressPercent + '%' }">
              </div>
            </div>
            <span class="progress-text">{{ status.untrainedFeedbackCount }} / {{ status.autoTriggerThreshold }}</span>
          </div>
        </div>

        <!-- 当前训练任务 -->
        <div v-if="status.currentJob" class="current-job card-warn">
          <div class="job-header">
            <span class="job-badge running">运行中</span>
            <span class="job-meta">Job ID: {{ status.currentJob.jobId }}</span>
          </div>
          <div class="job-progress">
            <div class="job-progress-bar">
              <div class="job-progress-fill" :style="{ width: jobProgressPercent + '%' }"></div>
            </div>
            <span class="job-progress-text">
              {{ status.currentJob.currentEpoch || 0 }} / {{ status.currentJob.totalEpochs || 5 }} 轮
            </span>
          </div>
        </div>

        <!-- 手动触发 -->
        <div class="trigger-section">
          <div class="trigger-info">
            <span class="muted small">当前待训练反馈：{{ status.untrainedFeedbackCount }} 条，至少需要 5 条才能触发训练</span>
          </div>
          <button type="button" class="btn btn-primary"
            :disabled="!status.canTriggerManually || triggering"
            @click="manualTrigger">
            {{ triggering ? '训练启动中...' : '手动触发训练' }}
          </button>
        </div>

        <p v-if="triggerMsg" class="trigger-msg" :class="triggerSuccess ? 'msg-success' : 'msg-error'">
          {{ triggerMsg }}
        </p>
      </section>
    </section>

    <!-- ===== 训练管理 ===== -->
    <section v-if="activeTab === 'train'">
      <section class="card pad">
        <div class="toolbar">
          <h3>训练管理</h3>
          <button type="button" class="btn btn-ghost btn-sm" :disabled="loading" @click="loadStatus">
            {{ loading ? '刷新...' : '刷新状态' }}
          </button>
        </div>

        <div v-if="status.currentJob" class="live-log">
          <div class="log-header">
            <span>训练日志 (实时)</span>
            <span class="job-meta">Job: {{ status.currentJob.jobId }}</span>
          </div>
          <div class="log-body" ref="logEl">
            <div v-for="(line, i) in status.logLines" :key="i" class="log-line">{{ line }}</div>
            <div v-if="!status.logLines || !status.logLines.length" class="muted">暂无日志...</div>
          </div>
        </div>

        <div v-else class="empty-state">
          <p class="muted">当前无训练任务运行</p>
          <button type="button" class="btn btn-primary" @click="switchTab('stats')">去触发训练</button>
        </div>
      </section>

      <section v-if="lastCompleted" class="card pad" style="margin-top:1rem">
        <h3>上次训练结果</h3>
        <div class="result-grid">
          <div class="result-item">
            <span class="result-label">版本</span>
            <span class="result-value">v{{ lastCompleted.version }}</span>
          </div>
          <div class="result-item">
            <span class="result-label">触发方式</span>
            <span class="result-value">{{ lastCompleted.triggerType }}</span>
          </div>
          <div class="result-item">
            <span class="result-label">样本数</span>
            <span class="result-value">{{ lastCompleted.feedbackCount }} 条</span>
          </div>
          <div class="result-item">
            <span class="result-label">F1 Score</span>
            <span class="result-value primary">{{ lastCompleted.bestF1 != null ? lastCompleted.bestF1.toFixed(4) : '—' }}</span>
          </div>
          <div class="result-item">
            <span class="result-label">准确率</span>
            <span class="result-value">{{ lastCompleted.bestAccuracy != null ? lastCompleted.bestAccuracy.toFixed(4) : '—' }}</span>
          </div>
          <div class="result-item">
            <span class="result-label">精确率</span>
            <span class="result-value">{{ lastCompleted.precision != null ? lastCompleted.precision.toFixed(4) : '—' }}</span>
          </div>
          <div class="result-item">
            <span class="result-label">召回率</span>
            <span class="result-value">{{ lastCompleted.recall != null ? lastCompleted.recall.toFixed(4) : '—' }}</span>
          </div>
          <div class="result-item">
            <span class="result-label">完成时间</span>
            <span class="result-value">{{ formatTime(lastCompleted.completedAt) }}</span>
          </div>
        </div>
        <div class="result-actions">
          <button type="button" class="btn btn-primary"
            :disabled="deploying || lastCompleted.status !== 'COMPLETED'"
            @click="doDeploy(lastCompleted)">
            {{ deploying ? '部署中...' : '部署此模型' }}
          </button>
        </div>
        <p v-if="deployMsg" class="trigger-msg" :class="deploySuccess ? 'msg-success' : 'msg-error'">
          {{ deployMsg }}
        </p>
      </section>
    </section>

    <!-- ===== 历史记录 ===== -->
    <section v-if="activeTab === 'history'">
      <section class="card pad">
        <div class="toolbar">
          <h3>训练历史记录</h3>
          <button type="button" class="btn btn-ghost btn-sm" :disabled="loading" @click="loadHistory">
            {{ loading ? '加载中...' : '刷新' }}
          </button>
        </div>

        <div v-if="loading" class="loading-state">
          <div class="spinner"></div>
          <p class="muted">加载中…</p>
        </div>

        <div v-else-if="!history.length" class="empty-state">
          <p class="muted">暂无训练记录</p>
        </div>

        <div v-else class="table-wrap">
          <table class="simple">
            <thead>
              <tr>
                <th>版本</th>
                <th>状态</th>
                <th>触发方式</th>
                <th>样本数</th>
                <th>F1</th>
                <th>准确率</th>
                <th>完成时间</th>
                <th>操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="h in history" :key="h.id">
                <td>v{{ h.version }}</td>
                <td>
                  <span class="tag" :class="'tag-' + statusClass(h.status)">{{ h.status }}</span>
                </td>
                <td>{{ h.triggerType }}</td>
                <td>{{ h.feedbackCount }}</td>
                <td>{{ h.bestF1 != null ? h.bestF1.toFixed(4) : '—' }}</td>
                <td>{{ h.bestAccuracy != null ? h.bestAccuracy.toFixed(4) : '—' }}</td>
                <td>{{ formatTime(h.completedAt) }}</td>
                <td>
                  <div class="action-btns">
                    <button v-if="h.status === 'COMPLETED'" type="button"
                      class="btn btn-ghost btn-sm"
                      :disabled="deploying === h.jobId"
                      @click="doDeploy(h)">
                      {{ deploying === h.jobId ? '部署中...' : '部署' }}
                    </button>
                    <button type="button" class="btn btn-ghost btn-sm"
                      @click="viewReport(h)">报告</button>
                  </div>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </section>
    </section>

    <!-- ===== 评估报告 ===== -->
    <section v-if="activeTab === 'reports'">
      <section class="card pad">
        <div class="toolbar">
          <h3>评估报告</h3>
          <button type="button" class="btn btn-ghost btn-sm" :disabled="loading" @click="loadHistory">
            {{ loading ? '加载中...' : '刷新' }}
          </button>
        </div>

        <div v-if="!reportJob" class="empty-state">
          <p class="muted">请从"历史记录"中选择一个版本查看报告</p>
        </div>

        <div v-else class="report-detail">
          <div class="report-header">
            <h3>训练报告 — v{{ reportJob.version }}</h3>
            <div class="report-meta">
              <span>架构: {{ reportJob.arch }}</span>
              <span>样本数: {{ reportJob.feedbackCount }}</span>
              <span>触发: {{ reportJob.triggerType }}</span>
              <span>开始: {{ formatTime(reportJob.startedAt) }}</span>
              <span>完成: {{ formatTime(reportJob.completedAt) }}</span>
            </div>
          </div>

          <div class="metrics-grid" v-if="reportJob.reportJson">
            <div class="metric-card" v-for="(v, k) in parsedReport" :key="k">
              <div class="metric-label">{{ metricLabel(k) }}</div>
              <div class="metric-val" :class="metricClass(k, v)">{{ v }}</div>
            </div>
          </div>

          <div v-if="reportJob.status === 'FAILED'" class="error-box">
            <strong>错误信息:</strong> {{ reportJob.errorMessage }}
          </div>
        </div>
      </section>
    </section>

    <!-- 确认对话框 -->
    <div v-if="confirm" class="overlay" @click.self="confirm = null">
      <div class="modal card">
        <h3>确认模型部署</h3>
        <p>确定要将训练版本 <strong>v{{ confirm.version }}</strong> 生成的模型部署到线上吗？</p>
        <p class="muted small">部署后，所有新的推理请求将使用新模型。</p>
        <div class="modal-actions">
          <button type="button" class="btn btn-ghost" @click="confirm = null">取消</button>
          <button type="button" class="btn btn-primary" @click="doDeployConfirmed">确认部署</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted, nextTick } from 'vue'
import * as api from '@/api/doctor'

const tabs = [
  { id: 'stats', label: '模型状态' },
  { id: 'train', label: '训练管理' },
  { id: 'history', label: '历史记录' },
  { id: 'reports', label: '评估报告' },
]
const activeTab = ref('stats')
const loading = ref(false)
const triggering = ref(false)
const deploying = ref(null)
const triggerMsg = ref('')
const triggerSuccess = ref(false)
const deployMsg = ref('')
const deploySuccess = ref(false)
const confirm = ref(null)
const reportJob = ref(null)

const status = ref({})
const history = ref([])
const logEl = ref(null)

let pollTimer = null

function switchTab(id) {
  activeTab.value = id
  if (id === 'stats') loadStatus()
  if (id === 'history') loadHistory()
  if (id === 'train') startPolling()
  else stopPolling()
}

async function loadStatus() {
  loading.value = true
  try {
    status.value = await api.getTrainingStatus()
    if (status.value.currentJob) startPolling()
  } catch (e) {
    console.error(e)
  } finally {
    loading.value = false
  }
}

async function loadHistory() {
  loading.value = true
  try {
    history.value = await api.getTrainingHistory()
  } catch (e) {
    console.error(e)
  } finally {
    loading.value = false
  }
}

async function manualTrigger() {
  triggering.value = true
  triggerMsg.value = ''
  try {
    const res = await api.triggerTraining()
    if (res.success) {
      triggerSuccess.value = true
      triggerMsg.value = '训练已启动，Job ID: ' + res.jobId + '，版本: v' + res.version
      startPolling()
      await loadStatus()
    } else {
      triggerSuccess.value = false
      triggerMsg.value = res.message || '启动失败'
    }
  } catch (e) {
    triggerSuccess.value = false
    triggerMsg.value = e.message
  } finally {
    triggering.value = false
  }
}

function doDeploy(job) {
  confirm.value = job
}

async function doDeployConfirmed() {
  const job = confirm.value
  confirm.value = null
  deploying.value = job.jobId
  deployMsg.value = ''
  try {
    const res = await api.deployModel(job.jobId)
    deploySuccess.value = !!res.success
    deployMsg.value = res.message || (res.success ? '部署成功' : '部署失败')
    if (res.success) await loadStatus()
  } catch (e) {
    deploySuccess.value = false
    deployMsg.value = e.message
  } finally {
    deploying.value = null
  }
}

function viewReport(h) {
  reportJob.value = h
  activeTab.value = 'reports'
}

const lastCompleted = computed(() => {
  if (!history.value.length) return null
  return history.value.find(h => h.status === 'COMPLETED') || null
})

const progressPercent = computed(() => {
  const total = status.value.autoTriggerThreshold || 100
  const untrained = status.value.untrainedFeedbackCount || 0
  return Math.min(100, Math.round((untrained / total) * 100))
})

const jobProgressPercent = computed(() => {
  const job = status.value.currentJob
  if (!job) return 0
  const cur = job.currentEpoch || 0
  const total = job.totalEpochs || 5
  return total > 0 ? Math.round((cur / total) * 100) : 0
})

const parsedReport = computed(() => {
  if (!reportJob.value?.reportJson) return {}
  try {
    return JSON.parse(reportJob.value.reportJson)
  } catch {
    return {}
  }
})

function statusClass(s) {
  if (s === 'COMPLETED') return 'done'
  if (s === 'RUNNING') return 'running'
  if (s === 'FAILED') return 'error'
  return 'pending'
}

function metricLabel(k) {
  const map = {
    total_feedback_samples: '样本总数', vote1_count: '准确样本', vote0_count: '不准确样本',
    train_samples: '训练样本', val_samples: '验证样本', best_val_f1: '最优 F1',
    accuracy: '准确率', precision: '精确率', recall: '召回率',
    f1: 'F1', tp: 'TP', fp: 'FP', fn: 'FN', tn: 'TN',
    epochs: '训练轮数', lr: '学习率', batch_size: '批大小',
    version: '版本', arch: '架构',
  }
  return map[k] || k
}

function metricClass(k, v) {
  if (['best_val_f1', 'accuracy', 'precision', 'recall', 'f1'].includes(k)) {
    if (v >= 0.8) return 'metric-high'
    if (v >= 0.6) return 'metric-mid'
    if (v != null) return 'metric-low'
  }
  return ''
}

function formatTime(t) {
  if (!t) return '—'
  return String(t).replace('T', ' ').slice(0, 19)
}

function startPolling() {
  stopPolling()
  pollTimer = setInterval(async () => {
    await loadStatus()
    await nextTick()
    if (logEl.value) logEl.value.scrollTop = logEl.value.scrollHeight
  }, 5000)
}

function stopPolling() {
  if (pollTimer) {
    clearInterval(pollTimer)
    pollTimer = null
  }
}

onMounted(() => {
  loadStatus()
  loadHistory()
})

onUnmounted(stopPolling)
</script>

<style scoped>
.view { max-width: 960px; }
.head { margin-bottom: 1.25rem; }
.pad { padding: 1.5rem; }
.toolbar {
  display: flex; justify-content: space-between; align-items: center;
  margin-bottom: 1rem; flex-wrap: wrap; gap: 0.75rem;
}
.toolbar h3 { margin: 0; }
.toolbar-right { display: flex; gap: 0.5rem; align-items: center; }

.tabs {
  display: flex; border-bottom: 2px solid var(--border);
  margin-bottom: 1.25rem;
}
.tab-btn {
  padding: 0.6rem 1.4rem; border: none; background: none;
  cursor: pointer; font-size: 0.9rem; color: #666;
  border-bottom: 2px solid transparent; margin-bottom: -2px;
  transition: color 0.2s;
}
.tab-btn:hover { color: var(--primary); }
.tab-btn.active { color: var(--primary); border-bottom-color: var(--primary); font-weight: 600; }

.model-info {
  background: #f8fafa; border: 1px solid var(--border);
  border-radius: var(--radius-sm); padding: 1rem; margin-bottom: 1rem;
}
.info-row {
  display: flex; justify-content: space-between; padding: 0.3rem 0;
  border-bottom: 1px solid var(--border);
}
.info-row:last-child { border-bottom: none; }
.info-label { color: var(--text-muted); font-size: 0.85rem; }
.info-value { font-weight: 600; }

.feedback-stats {
  display: grid; grid-template-columns: repeat(3, 1fr); gap: 1rem; margin-bottom: 1rem;
}
.stat-card {
  background: white; border: 1px solid var(--border);
  border-radius: var(--radius-sm); padding: 1rem; text-align: center;
}
.stat-num { font-size: 2rem; font-weight: 700; display: block; }
.stat-num.warning { color: #ff9800; }
.stat-num.success { color: var(--primary); }
.stat-label { font-size: 0.78rem; color: var(--text-muted); display: block; margin-top: 0.2rem; }

.progress-section { margin-bottom: 1.25rem; }
.progress-header { display: flex; justify-content: space-between; margin-bottom: 0.5rem; }
.progress-label { font-weight: 600; font-size: 0.88rem; }
.progress-desc { font-size: 0.78rem; color: var(--text-muted); }
.progress-bar-wrap { display: flex; align-items: center; gap: 0.75rem; }
.progress-bar {
  flex: 1; height: 10px; background: #e0e0e0; border-radius: 5px; overflow: hidden;
}
.progress-fill {
  height: 100%; background: var(--primary); border-radius: 5px;
  transition: width 0.3s;
}
.progress-fill.ready { background: #4caf50; }
.progress-text { font-size: 0.82rem; color: var(--text-muted); min-width: 70px; text-align: right; }

.current-job {
  background: #fff8e1; border: 1px solid #ffe082;
  border-radius: var(--radius-sm); padding: 1rem; margin-bottom: 1.25rem;
}
.job-header { display: flex; align-items: center; gap: 0.75rem; margin-bottom: 0.6rem; }
.job-badge {
  padding: 0.15rem 0.5rem; border-radius: 10px; font-size: 0.75rem; font-weight: 600;
}
.job-badge.running { background: #e3f2fd; color: #1565c0; }
.job-meta { font-size: 0.78rem; color: var(--text-muted); }
.job-progress { display: flex; align-items: center; gap: 0.75rem; }
.job-progress-bar { flex: 1; height: 6px; background: #e0e0e0; border-radius: 3px; overflow: hidden; }
.job-progress-fill { height: 100%; background: #1565c0; border-radius: 3px; transition: width 0.5s; }
.job-progress-text { font-size: 0.82rem; color: var(--text-muted); min-width: 60px; }

.trigger-section { display: flex; align-items: center; justify-content: space-between; flex-wrap: wrap; gap: 0.75rem; }
.trigger-msg { margin: 0.5rem 0 0; font-size: 0.85rem; }
.msg-success { color: #2e7d32; }
.msg-error { color: #c62828; }

/* 训练管理 */
.live-log {
  background: #1e1e1e; border-radius: var(--radius-sm); overflow: hidden; margin-bottom: 1rem;
}
.log-header {
  background: #2d2d2d; padding: 0.5rem 1rem;
  display: flex; justify-content: space-between; align-items: center;
}
.log-header span { color: #aaa; font-size: 0.82rem; }
.log-body {
  height: 320px; overflow-y: auto; padding: 0.75rem 1rem;
  font-family: 'Courier New', monospace; font-size: 0.8rem;
}
.log-line { color: #4fc3f7; line-height: 1.6; }
.log-line:hover { background: rgba(255,255,255,0.05); }

/* 历史记录 */
.loading-state { text-align: center; padding: 2rem; }
.spinner {
  width: 24px; height: 24px; border: 3px solid var(--border);
  border-top-color: var(--primary); border-radius: 50%;
  animation: spin 0.7s linear infinite; margin: 0 auto 0.75rem;
}
@keyframes spin { to { transform: rotate(360deg); } }
.empty-state { text-align: center; padding: 2rem; }
.table-wrap { overflow-x: auto; }
.btn-sm { padding: 0.3rem 0.55rem; font-size: 0.8rem; }

.tag {
  display: inline-block; padding: 0.15rem 0.45rem; border-radius: 10px;
  font-size: 0.72rem; font-weight: 600;
}
.tag-done { background: #e8f5e9; color: #2e7d32; }
.tag-running { background: #e3f2fd; color: #1565c0; }
.tag-error { background: #ffebee; color: #c62828; }
.tag-pending { background: #f5f5f5; color: #9e9e9e; }
.tag-failed { background: #ffebee; color: #c62828; }

.action-btns { display: flex; gap: 0.4rem; }

/* 训练结果 */
.result-grid { display: grid; grid-template-columns: repeat(4, 1fr); gap: 0.75rem; margin: 1rem 0; }
.result-item { background: #f8fafa; border: 1px solid var(--border); border-radius: var(--radius-sm); padding: 0.75rem; text-align: center; }
.result-label { font-size: 0.72rem; color: var(--text-muted); display: block; margin-bottom: 0.3rem; }
.result-value { font-size: 1rem; font-weight: 700; display: block; }
.result-value.primary { color: var(--primary); }
.result-actions { margin-top: 1rem; display: flex; gap: 0.75rem; }

/* 评估报告 */
.report-header { margin-bottom: 1.25rem; }
.report-header h3 { margin: 0 0 0.5rem; }
.report-meta { display: flex; gap: 1.5rem; flex-wrap: wrap; font-size: 0.82rem; color: var(--text-muted); }
.metrics-grid { display: grid; grid-template-columns: repeat(4, 1fr); gap: 0.75rem; }
.metric-card { background: white; border: 1px solid var(--border); border-radius: var(--radius-sm); padding: 1rem; text-align: center; }
.metric-label { font-size: 0.72rem; color: var(--text-muted); margin-bottom: 0.3rem; }
.metric-val { font-size: 1.2rem; font-weight: 700; }
.metric-high { color: #2e7d32; }
.metric-mid { color: #f57f17; }
.metric-low { color: #c62828; }
.error-box { background: #ffebee; border: 1px solid #ffcdd2; border-radius: var(--radius-sm); padding: 1rem; margin-top: 1rem; color: #c62828; }

/* 弹窗 */
.overlay {
  position: fixed; inset: 0; background: rgba(22, 56, 52, 0.4);
  display: flex; align-items: center; justify-content: center; padding: 1rem; z-index: 50;
}
.modal { width: 100%; max-width: 420px; padding: 1.5rem; }
.modal h3 { margin-top: 0; }
.modal p { margin: 0.75rem 0; line-height: 1.5; }
.modal-actions { display: flex; justify-content: flex-end; gap: 0.5rem; margin-top: 1rem; }
</style>
