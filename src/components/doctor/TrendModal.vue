<template>
  <div v-if="visible" class="overlay" @click.self="$emit('close')">
    <div class="modal-trend">
      <!-- 标题栏 -->
      <div class="modal-header">
        <div>
          <h3>病情趋势分析报告</h3>
          <p class="muted small" v-if="userName">患者：{{ userName }}（ID: {{ userId }}）</p>
        </div>
        <div class="header-actions">
          <button class="refresh-btn" @click="load" :disabled="loading">
            <span :class="{ spinning: loading }">&#8635;</span> 刷新
          </button>
          <button class="close-btn" @click="$emit('close')">&#10005;</button>
        </div>
      </div>

      <!-- 加载中 -->
      <div v-if="loading" class="loading-state">
        <div class="spinner"></div>
        <p class="muted">正在分析检测数据...</p>
      </div>

      <!-- 数据不足 -->
      <div v-else-if="!trend || trend.recordCount === 0" class="empty-state">
        <div class="empty-icon">&#128269;</div>
        <h4>暂无检测数据</h4>
        <p class="muted">该患者暂无皮肤检测记录，无法生成趋势报告。</p>
      </div>

      <!-- 检测次数不足 -->
      <div v-else-if="trend.recordCount < 2" class="empty-state">
        <div class="empty-icon">&#128276;</div>
        <h4>数据不足以生成趋势</h4>
        <p class="muted">该患者仅有 {{ trend.recordCount }} 次检测记录，至少需要 2 次检测才能分析趋势。</p>
      </div>

      <!-- 分析报告主体 -->
      <div v-else class="report-body">

        <!-- 趋势概览卡片 -->
        <div class="summary-cards">
          <div class="summary-card status-card" :class="'status-' + trend.trendStatusColor">
            <div class="status-icon">{{ trendIcon }}</div>
            <div class="status-info">
              <div class="status-label">总体趋势</div>
              <div class="status-value">{{ trend.trendStatusText }}</div>
            </div>
          </div>

          <div class="summary-card">
            <div class="card-label">检测次数</div>
            <div class="card-value primary">{{ trend.recordCount }} 次</div>
          </div>

          <div class="summary-card">
            <div class="card-label">监测时长</div>
            <div class="card-value">{{ trend.daySpan || 0 }} 天</div>
          </div>

          <div class="summary-card">
            <div class="card-label">综合评分</div>
            <div class="card-value" :class="trendScoreClass">{{ trendScoreDisplay }}</div>
          </div>
        </div>

        <!-- 趋势解读 -->
        <div class="summary-text">
          <h4>趋势解读</h4>
          <p>{{ trend.summary }}</p>
        </div>

        <!-- 趋势图表 -->
        <div class="chart-section">
          <h4>恶性概率趋势图</h4>
          <p class="muted small" style="margin-bottom: 0.75rem">
            横轴为检测时间，纵轴为恶性概率（0-100%）
          </p>
          <div class="chart-container">
            <svg v-if="chartData.length > 0" :viewBox="`0 0 ${chartW} ${chartH}`" class="trend-chart">
              <line v-for="y in yGridLines" :key="'yg'+y"
                :x1="paddingL" :y1="y" :x2="chartW - paddingR" :y2="y"
                stroke="#e0e7e5" stroke-width="1" stroke-dasharray="4,4" />
              <text v-for="label in yLabels" :key="'yl'+label.val"
                :x="paddingL - 8" :y="label.y + 4" text-anchor="end"
                font-size="11" fill="#6b7c78">{{ label.val }}%</text>
              <line v-if="yGridLines.length"
                :x1="paddingL" :y1="probToY(0.25)" :x2="chartW - paddingR" :y2="probToY(0.25)"
                stroke="#ffc107" stroke-width="1.5" stroke-dasharray="6,3" opacity="0.6" />
              <polyline
                :points="polylinePoints"
                fill="none"
                :stroke="lineColor"
                stroke-width="2.5"
                stroke-linejoin="round"
                stroke-linecap="round" />
              <g v-for="(pt, i) in processedChartData" :key="'pt'+i">
                <circle :cx="pt.x" :cy="pt.y" r="5"
                  :fill="pt.color" :stroke="pt.color" stroke-width="1.5"
                  class="data-point" />
                <title>{{ formatTime(pt.time) }}：{{ (pt.prob * 100).toFixed(1) }}%</title>
              </g>
            </svg>
          </div>
          <div class="chart-legend">
            <span class="legend-item"><span class="dot" style="background:#4caf50"></span> 低风险 (&lt;25%)</span>
            <span class="legend-item"><span class="dot" style="background:#ff9800"></span> 中风险 (25-50%)</span>
            <span class="legend-item"><span class="dot" style="background:#f44336"></span> 高风险 (≥75%)</span>
          </div>
        </div>

        <!-- 检测记录列表 -->
        <div class="records-section">
          <h4>历次检测详情</h4>
          <div class="records-list">
            <div v-for="(pt, i) in processedChartData" :key="pt.id"
              class="record-item" :class="'risk-' + pt.riskLevel">
              <div class="record-rank">{{ i + 1 }}</div>
              <div class="record-main">
                <div class="record-top">
                  <span class="risk-tag" :class="'tag-' + pt.riskLevel">{{ pt.riskLevelText }}</span>
                  <span class="record-time muted">{{ formatTime(pt.time) }}</span>
                </div>
                <div class="record-metrics">
                  <span>恶性概率: <strong>{{ (pt.prob * 100).toFixed(1) }}%</strong></span>
                  <span class="muted">置信度 {{ ((pt.confidence || pt.prob) * 100).toFixed(0) }}%</span>
                  <span class="muted">{{ pt.classNameCn || pt.className || '未知' }}</span>
                </div>
                <p v-if="pt.doctorAdvice" class="doctor-note">
                  <span class="note-label">医生建议：</span>{{ pt.doctorAdvice }}
                </p>
              </div>
            </div>
          </div>
        </div>

      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, watch } from 'vue'
import * as api from '@/api/doctor'

const props = defineProps({
  visible: { type: Boolean, default: false },
  userId: { type: Number, required: true },
  userName: { type: String, default: '' },
})

const emit = defineEmits(['close'])

const trend = ref(null)
const loading = ref(false)

const chartW = 680
const chartH = 220
const paddingL = 50
const paddingR = 20
const paddingT = 20
const paddingB = 35

const chartData = computed(() => {
  if (!trend.value?.points) return []
  return trend.value.points.map(pt => ({
    id: pt.id,
    prob: pt.probMalignant || 0,
    confidence: pt.confidence,
    time: pt.createTime,
    classNameCn: pt.classNameCn,
    className: pt.className,
    riskLevel: pt.riskLevel,
    riskLevelText: pt.riskLevelText,
    doctorAdvice: pt.doctorAdvice,
    color: riskColor(pt.probMalignant || 0),
  }))
})

const chartAreaW = computed(() => chartW - paddingL - paddingR)
const chartAreaH = computed(() => chartH - paddingT - paddingB)
const yMin = 0
const yMax = 1

function probToY(prob) {
  return paddingT + chartAreaH.value * (1 - (prob - yMin) / (yMax - yMin))
}

function timeToX(time) {
  const pts = chartData.value
  if (pts.length < 2) return paddingL + chartAreaW.value / 2
  const times = pts.map(p => new Date(p.time).getTime())
  const minT = times[0], maxT = times[times.length - 1]
  const range = maxT - minT || 1
  return paddingL + ((new Date(time).getTime() - minT) / range) * chartAreaW.value
}

const polylinePoints = computed(() => {
  if (chartData.value.length === 0) return ''
  return chartData.value.map(pt => {
    const x = timeToX(pt.time)
    const y = probToY(pt.prob)
    return `${x},${y}`
  }).join(' ')
})

const yGridLines = computed(() => {
  return [0, 0.25, 0.5, 0.75, 1].map(v => probToY(v))
})

const yLabels = computed(() => {
  return [0, 0.25, 0.5, 0.75, 1].map(v => ({ val: Math.round(v * 100), y: probToY(v) }))
})

const processedChartData = computed(() => {
  if (!chartData.value.length) return []
  const times = chartData.value.map(p => new Date(p.time).getTime())
  const minT = Math.min(...times), maxT = Math.max(...times)
  const range = maxT - minT || 1
  return chartData.value.map(pt => ({
    ...pt,
    x: paddingL + ((new Date(pt.time).getTime() - minT) / range) * chartAreaW.value,
    y: probToY(pt.prob),
  }))
})

function riskColor(prob) {
  if (prob >= 0.75) return '#f44336'
  if (prob >= 0.50) return '#ff9800'
  if (prob >= 0.25) return '#ffc107'
  return '#4caf50'
}

const lineColor = computed(() => {
  if (!trend.value) return '#4caf50'
  switch (trend.value.trendStatus) {
    case 'WORSENING': return '#f44336'
    case 'IMPROVING': return '#4caf50'
    case 'STABLE':    return '#2196f3'
    default:          return '#9e9e9e'
  }
})

const trendIcon = computed(() => {
  if (!trend.value) return '?'
  switch (trend.value.trendStatus) {
    case 'WORSENING': return '\u26A0\uFE0F'
    case 'IMPROVING': return '\u2705'
    case 'STABLE':    return '\uD83D\uDCCA'
    default:          return '\u2753'
  }
})

const trendScoreDisplay = computed(() => {
  if (trend.value?.trendScore == null) return '—'
  const s = trend.value.trendScore
  if (s > 0) return `+${(s * 100).toFixed(0)}（偏恶性）`
  if (s < 0) return `${(s * 100).toFixed(0)}（偏良性）`
  return '0（中性）'
})

const trendScoreClass = computed(() => {
  if (trend.value?.trendScore == null) return ''
  const s = trend.value.trendScore
  if (s > 0.1) return 'text-danger'
  if (s < -0.1) return 'text-success'
  return 'text-info'
})

async function load() {
  loading.value = true
  try {
    trend.value = await api.doctorPatientTrend(props.userId)
  } catch (e) {
    console.error('Failed to load trend:', e)
    trend.value = null
  } finally {
    loading.value = false
  }
}

function formatTime(t) {
  if (!t) return '—'
  return String(t).replace('T', ' ').slice(0, 16)
}

watch(() => props.visible, (val) => {
  if (val) {
    trend.value = null
    load()
  }
})
</script>

<style scoped>
.overlay {
  position: fixed;
  inset: 0;
  background: rgba(22, 56, 52, 0.45);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 1rem;
  z-index: 100;
}
.modal-trend {
  background: white;
  border-radius: var(--radius);
  width: 100%;
  max-width: 860px;
  max-height: 90vh;
  overflow-y: auto;
  padding: 1.5rem;
  box-shadow: 0 8px 32px rgba(0,0,0,0.2);
}
.modal-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  margin-bottom: 1.25rem;
  flex-wrap: wrap;
  gap: 0.75rem;
}
.modal-header h3 { margin: 0 0 0.2rem; }
.header-actions { display: flex; align-items: center; gap: 0.5rem; }

.loading-state, .empty-state {
  text-align: center;
  padding: 2.5rem 1rem;
}
.empty-icon { font-size: 2.5rem; margin-bottom: 0.75rem; }
.empty-state h4 { margin: 0 0 0.5rem; }
.empty-state p { margin: 0.25rem 0; font-size: 0.88rem; }

.spinner {
  width: 36px; height: 36px;
  border: 3px solid var(--primary-soft);
  border-top-color: var(--primary);
  border-radius: 50%;
  animation: spin 0.8s linear infinite;
  margin: 0 auto 0.75rem;
}
@keyframes spin { to { transform: rotate(360deg); } }
.spinning { display: inline-block; animation: spin 0.8s linear infinite; }

.refresh-btn {
  display: flex; align-items: center; gap: 0.3rem;
  padding: 0.35rem 0.75rem; border: 1.5px solid var(--primary);
  border-radius: var(--radius-sm); background: white;
  color: var(--primary); cursor: pointer; font-size: 0.85rem;
  font-family: inherit; transition: all 0.15s;
}
.refresh-btn:hover:not(:disabled) { background: var(--primary); color: white; }
.refresh-btn:disabled { opacity: 0.5; cursor: default; }

.close-btn {
  background: none; border: none; font-size: 1.4rem;
  cursor: pointer; color: var(--text-muted); line-height: 1;
  padding: 0.2rem 0.4rem; border-radius: 4px;
}
.close-btn:hover { background: var(--primary-soft); color: var(--primary); }

/* 概览卡片 */
.summary-cards {
  display: grid;
  grid-template-columns: 2fr 1fr 1fr 1.5fr;
  gap: 0.75rem;
  margin-bottom: 1rem;
}
.summary-card {
  background: white;
  border: 1px solid var(--border);
  border-radius: var(--radius-sm);
  padding: 0.75rem 1rem;
}
.status-card { display: flex; align-items: center; gap: 0.75rem; }
.status-icon { font-size: 2rem; line-height: 1; }
.status-label { font-size: 0.75rem; color: var(--text-muted); margin-bottom: 0.1rem; }
.status-value { font-size: 1.3rem; font-weight: 700; }

.status-WORSENING { background: #fff5f5; border-color: #ffcdd2; }
.status-WORSENING .status-value { color: #c62828; }
.status-IMPROVING { background: #f1f8e9; border-color: #c8e6c9; }
.status-IMPROVING .status-value { color: #2e7d32; }
.status-STABLE { background: #e3f2fd; border-color: #bbdefb; }
.status-STABLE .status-value { color: #1565c0; }
.status-UNKNOWN { background: #f5f5f5; border-color: #e0e0e0; }
.status-UNKNOWN .status-value { color: #757575; }

.card-label { font-size: 0.72rem; color: var(--text-muted); margin-bottom: 0.1rem; }
.card-value { font-size: 1.1rem; font-weight: 600; }
.card-value.primary { color: var(--primary); }

/* 趋势解读 */
.summary-text {
  background: #f8fafa;
  border: 1px solid var(--border);
  border-radius: var(--radius-sm);
  padding: 0.75rem 1rem;
  margin-bottom: 1rem;
}
.summary-text h4 { margin: 0 0 0.5rem; font-size: 0.95rem; }
.summary-text p { margin: 0; font-size: 0.88rem; line-height: 1.65; color: var(--text); }

/* 图表 */
.chart-section {
  background: white;
  border: 1px solid var(--border);
  border-radius: var(--radius-sm);
  padding: 1rem;
  margin-bottom: 1rem;
}
.chart-section h4 { margin: 0 0 0.25rem; font-size: 0.95rem; }
.chart-container { width: 100%; overflow-x: auto; }
.trend-chart { width: 100%; min-height: 220px; }
.data-point { cursor: pointer; }
.chart-legend {
  display: flex; gap: 1.25rem; flex-wrap: wrap;
  margin-top: 0.5rem; font-size: 0.78rem;
}
.legend-item { display: flex; align-items: center; gap: 0.3rem; }
.dot { display: inline-block; width: 9px; height: 9px; border-radius: 50%; }

/* 记录列表 */
.records-section h4 { margin: 0 0 0.75rem; font-size: 0.95rem; }
.records-list { display: flex; flex-direction: column; gap: 0.5rem; max-height: 320px; overflow-y: auto; }
.record-item {
  display: flex; align-items: flex-start; gap: 0.75rem;
  padding: 0.75rem 1rem;
  border-radius: var(--radius-sm);
  border-left: 3px solid transparent;
}
.record-item.risk-HIGH    { border-left-color: #f44336; background: #fff8f8; }
.record-item.risk-MEDIUM  { border-left-color: #ff9800; background: #fffbf0; }
.record-item.risk-LOW     { border-left-color: #ffc107; background: #fffef5; }
.record-item.risk-MINIMAL { border-left-color: #4caf50; background: #f5fbf5; }

.record-rank {
  min-width: 24px; height: 24px;
  border-radius: 50%; background: var(--primary-soft);
  color: var(--primary); font-weight: 600; font-size: 0.78rem;
  display: flex; align-items: center; justify-content: center;
  flex-shrink: 0;
}
.record-main { flex: 1; }
.record-top {
  display: flex; align-items: center; gap: 0.6rem; margin-bottom: 0.3rem;
}
.risk-tag {
  font-size: 0.72rem; font-weight: 600;
  padding: 0.1rem 0.4rem; border-radius: 8px;
}
.tag-HIGH    { background: #ffebee; color: #c62828; }
.tag-MEDIUM  { background: #fff3e0; color: #e65100; }
.tag-LOW     { background: #fff8e1; color: #f57f17; }
.tag-MINIMAL { background: #e8f5e9; color: #2e7d32; }

.record-time { font-size: 0.78rem; }
.record-metrics {
  display: flex; gap: 1rem; font-size: 0.82rem;
  color: var(--text); flex-wrap: wrap;
}
.record-metrics strong { font-weight: 700; }
.doctor-note {
  margin: 0.4rem 0 0;
  padding: 0.35rem 0.6rem;
  background: var(--primary-soft);
  border-radius: var(--radius-sm);
  font-size: 0.8rem; line-height: 1.45;
}
.note-label { font-weight: 600; color: var(--primary); margin-right: 0.3rem; }

.text-danger { color: #c62828; }
.text-success { color: #2e7d32; }
.text-info { color: #1565c0; }
</style>
