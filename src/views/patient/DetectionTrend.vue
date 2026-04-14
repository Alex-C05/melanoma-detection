<template>
  <div class="view">
    <header class="head">
      <div class="head-row">
        <div>
          <h2>病情趋势分析报告</h2>
          <p class="muted">基于多次检测数据，综合评估病情变化趋势。</p>
        </div>
        <button class="refresh-btn" @click="load" :disabled="loading">
          <span :class="{ spinning: loading }">&#8635;</span> 刷新
        </button>
      </div>
    </header>

    <!-- 加载状态 -->
    <div v-if="loading" class="loading-state">
      <div class="spinner"></div>
      <p>正在分析检测数据...</p>
    </div>

    <!-- 数据不足 -->
    <div v-else-if="!trend || trend.recordCount === 0" class="empty-state card pad">
      <div class="empty-icon">&#128269;</div>
      <h3>暂无检测数据</h3>
      <p class="muted">您还没有完成任何皮肤检测，暂时无法进行趋势分析。</p>
      <p class="muted">请前往「皮肤检测」页面进行首次检测。</p>
    </div>

    <!-- 分析报告主体 -->
    <div v-else class="report-body">

      <!-- 趋势概览卡片 -->
      <section class="summary-cards">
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
      </section>

      <!-- 趋势解读 -->
      <section class="summary-text card pad">
        <h3>趋势解读</h3>
        <p class="summary-content">{{ trend.summary }}</p>
      </section>

      <!-- 趋势图表 -->
      <section class="chart-section card pad">
        <h3>恶性概率趋势图</h3>
        <p class="muted small" style="margin-bottom: 1rem">
          横轴为检测时间，纵轴为恶性概率（0-100%），颜色区分风险等级
        </p>
        <div class="chart-container" ref="chartRef">
          <svg v-if="chartData.length > 0" :viewBox="`0 0 ${chartW} ${chartH}`" class="trend-chart">
            <!-- Y轴网格线 -->
            <line v-for="y in yGridLines" :key="'yg'+y"
              :x1="paddingL" :y1="y" :x2="chartW - paddingR" :y2="y"
              stroke="#e0e7e5" stroke-width="1" stroke-dasharray="4,4" />
            <!-- Y轴标签 -->
            <text v-for="label in yLabels" :key="'yl'+label.val"
              :x="paddingL - 8" :y="label.y + 4" text-anchor="end"
              font-size="11" fill="#6b7c78">{{ label.val }}%</text>
            <!-- 零风险参考线 25% -->
            <line v-if="yGridLines.length"
              :x1="paddingL" :y1="probToY(0.25)" :x2="chartW - paddingR" :y2="probToY(0.25)"
              stroke="#ffc107" stroke-width="1.5" stroke-dasharray="6,3" opacity="0.6" />
            <text v-if="yGridLines.length"
              :x="chartW - paddingR + 4" :y="probToY(0.25) + 4"
              font-size="10" fill="#f0a000">低风险阈值</text>

            <!-- 数据折线 -->
            <polyline
              :points="polylinePoints"
              fill="none"
              :stroke="lineColor"
              stroke-width="2.5"
              stroke-linejoin="round"
              stroke-linecap="round" />

            <!-- 数据点 -->
            <g v-for="(pt, i) in chartData" :key="'pt'+i">
              <circle :cx="pt.x" :cy="pt.y" :r="pt.r || 5"
                :fill="pt.color" :stroke="pt.color" stroke-width="1.5"
                class="data-point" />
              <!-- 悬停提示 -->
              <title>{{ formatTime(pt.time) }}：{{ (pt.prob * 100).toFixed(1) }}%</title>
            </g>
          </svg>
          <div v-else class="muted" style="text-align:center;padding:2rem">
            检测数据不足以绘制趋势图
          </div>
        </div>

        <!-- 图例 -->
        <div class="chart-legend">
          <span class="legend-item"><span class="dot" style="background:#4caf50"></span> 低风险 (&lt;25%)</span>
          <span class="legend-item"><span class="dot" style="background:#ff9800"></span> 中风险 (25-50%)</span>
          <span class="legend-item"><span class="dot" style="background:#f44336"></span> 高风险 (≥75%)</span>
        </div>
      </section>

      <!-- 检测记录列表 -->
      <section class="records-section">
        <h3>历次检测详情</h3>
        <div class="records-list">
          <div v-for="(pt, i) in chartData" :key="pt.id" class="record-item card"
               :class="'risk-' + pt.riskLevel">
            <div class="record-rank">{{ i + 1 }}</div>
            <div class="record-main">
              <div class="record-top">
                <span class="risk-tag" :class="'tag-' + pt.riskLevel">{{ pt.riskLevelText }}</span>
                <span class="record-time muted small">{{ formatTime(pt.time) }}</span>
              </div>
              <div class="record-metrics">
                <span>恶性概率: <strong>{{ (pt.prob * 100).toFixed(1) }}%</strong></span>
                <span class="muted small">置信度 {{ ((pt.confidence || pt.prob) * 100).toFixed(0) }}%</span>
                <span class="muted">{{ pt.classNameCn || pt.className || '未知' }}</span>
              </div>
              <p v-if="pt.doctorAdvice" class="doctor-note">
                <span class="note-label">医生建议：</span>{{ pt.doctorAdvice }}
              </p>
            </div>
          </div>
        </div>
      </section>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, nextTick } from 'vue'
import * as api from '@/api/patient'

const trend = ref(null)
const loading = ref(true)
const chartRef = ref(null)
const chartW = 700
const chartH = 280
const paddingL = 50
const paddingR = 20
const paddingT = 20
const paddingB = 40

const chartData = computed(() => {
  if (!trend.value?.points) return []
  return trend.value.points.map(pt => {
    const prob = pt.probMalignant || 0
    return {
      id: pt.id,
      prob,
      confidence: pt.confidence,
      time: pt.createTime,
      classNameCn: pt.classNameCn,
      riskLevel: pt.riskLevel,
      riskLevelText: pt.riskLevelText,
      doctorAdvice: pt.doctorAdvice,
      color: riskColor(prob),
    }
  })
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
  const lines = []
  for (let v = 0; v <= 1; v += 0.25) {
    lines.push(probToY(v))
  }
  return lines
})

const yLabels = computed(() => {
  const labels = []
  for (let v = 0; v <= 1; v += 0.25) {
    labels.push({ val: Math.round(v * 100), y: probToY(v) })
  }
  return labels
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
    default:           return '#9e9e9e'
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
    trend.value = await api.detectionTrend()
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

// 预处理 chartData 的 x/y 坐标
const processedChartData = computed(() => {
  if (!chartData.value.length) return []
  const times = chartData.value.map(p => new Date(p.time).getTime())
  const minT = Math.min(...times), maxT = Math.max(...times)
  const range = maxT - minT || 1

  return chartData.value.map(pt => {
    const x = paddingL + ((new Date(pt.time).getTime() - minT) / range) * chartAreaW.value
    const y = probToY(pt.prob)
    return { ...pt, x, y }
  })
})

onMounted(load)
</script>

<style scoped>
.view { max-width: 960px; }

.head { margin-bottom: 1.5rem; }
.head-row {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
}
.head-row h2 { margin: 0 0 0.25rem; }

.loading-state, .empty-state {
  text-align: center;
  padding: 3rem;
}
.empty-icon { font-size: 3rem; margin-bottom: 1rem; }
.empty-state h3 { margin: 0 0 0.5rem; }
.empty-state p { margin: 0.25rem 0; }

.spinner {
  width: 40px; height: 40px;
  border: 3px solid var(--primary-soft);
  border-top-color: var(--primary);
  border-radius: 50%;
  animation: spin 0.8s linear infinite;
  margin: 0 auto 1rem;
}
@keyframes spin { to { transform: rotate(360deg); } }

.spinning { display: inline-block; animation: spin 0.8s linear infinite; }

/* 概览卡片 */
.summary-cards {
  display: grid;
  grid-template-columns: 2fr 1fr 1fr 1.5fr;
  gap: 1rem;
  margin-bottom: 1.25rem;
}
.summary-card {
  background: white;
  border: 1px solid var(--border);
  border-radius: var(--radius);
  padding: 1rem 1.25rem;
}
.status-card {
  display: flex;
  align-items: center;
  gap: 1rem;
}
.status-icon { font-size: 2.5rem; line-height: 1; }
.status-label { font-size: 0.8rem; color: var(--text-muted); margin-bottom: 0.2rem; }
.status-value { font-size: 1.5rem; font-weight: 700; }

.status-WORSENING { background: #fff5f5; border-color: #ffcdd2; }
.status-WORSENING .status-value { color: #c62828; }
.status-IMPROVING { background: #f1f8e9; border-color: #c8e6c9; }
.status-IMPROVING .status-value { color: #2e7d32; }
.status-STABLE { background: #e3f2fd; border-color: #bbdefb; }
.status-STABLE .status-value { color: #1565c0; }
.status-UNKNOWN { background: #f5f5f5; border-color: #e0e0e0; }
.status-UNKNOWN .status-value { color: #757575; }

.card-label { font-size: 0.78rem; color: var(--text-muted); margin-bottom: 0.2rem; }
.card-value { font-size: 1.25rem; font-weight: 600; }
.card-value.primary { color: var(--primary); }

/* 趋势解读 */
.summary-text { margin-bottom: 1.25rem; }
.summary-text h3 { margin: 0 0 0.75rem; }
.summary-content {
  margin: 0;
  font-size: 0.95rem;
  line-height: 1.7;
  color: var(--text);
}

/* 图表 */
.chart-section { margin-bottom: 1.5rem; }
.chart-section h3 { margin: 0 0 0.5rem; }
.chart-container { width: 100%; overflow-x: auto; }
.trend-chart { width: 100%; height: auto; min-height: 280px; }
.data-point { cursor: pointer; transition: r 0.15s; }
.data-point:hover { r: 7; }
.chart-legend {
  display: flex; gap: 1.5rem; flex-wrap: wrap;
  margin-top: 0.75rem; font-size: 0.82rem;
}
.legend-item { display: flex; align-items: center; gap: 0.35rem; }
.dot { display: inline-block; width: 10px; height: 10px; border-radius: 50%; }

/* 记录列表 */
.records-section h3 { margin: 0 0 1rem; }
.records-list { display: flex; flex-direction: column; gap: 0.75rem; }
.record-item {
  display: flex;
  align-items: flex-start;
  gap: 1rem;
  padding: 1rem 1.25rem;
  border-radius: var(--radius);
  border-left: 4px solid transparent;
}
.record-item.risk-HIGH   { border-left-color: #f44336; background: #fff8f8; }
.record-item.risk-MEDIUM { border-left-color: #ff9800; background: #fffbf0; }
.record-item.risk-LOW    { border-left-color: #ffc107; background: #fffef5; }
.record-item.risk-MINIMAL { border-left-color: #4caf50; background: #f5fbf5; }

.record-rank {
  min-width: 28px; height: 28px;
  border-radius: 50%; background: var(--primary-soft);
  color: var(--primary); font-weight: 600; font-size: 0.85rem;
  display: flex; align-items: center; justify-content: center;
}
.record-main { flex: 1; }
.record-top {
  display: flex; align-items: center; gap: 0.75rem; margin-bottom: 0.4rem;
}
.risk-tag {
  font-size: 0.78rem; font-weight: 600;
  padding: 0.15rem 0.5rem; border-radius: 10px;
}
.tag-HIGH   { background: #ffebee; color: #c62828; }
.tag-MEDIUM { background: #fff3e0; color: #e65100; }
.tag-LOW    { background: #fff8e1; color: #f57f17; }
.tag-MINIMAL { background: #e8f5e9; color: #2e7d32; }

.record-metrics {
  display: flex; gap: 1.5rem; font-size: 0.88rem;
  color: var(--text); flex-wrap: wrap;
}
.record-metrics strong { font-weight: 700; }
.doctor-note {
  margin: 0.5rem 0 0;
  padding: 0.5rem 0.75rem;
  background: var(--primary-soft);
  border-radius: var(--radius-sm);
  font-size: 0.85rem; color: var(--text);
  line-height: 1.5;
}
.note-label { font-weight: 600; color: var(--primary); margin-right: 0.35rem; }

.text-danger { color: #c62828; }
.text-success { color: #2e7d32; }
.text-info { color: #1565c0; }

.pad { padding: 1.25rem; }

/* 刷新按钮 */
.refresh-btn {
  display: flex; align-items: center; gap: 0.4rem;
  padding: 0.5rem 1rem; border: 1.5px solid var(--primary);
  border-radius: var(--radius-sm); background: white;
  color: var(--primary); cursor: pointer; font-size: 0.9rem;
  font-family: inherit; transition: all 0.15s; white-space: nowrap;
}
.refresh-btn:hover:not(:disabled) { background: var(--primary); color: white; }
.refresh-btn:disabled { opacity: 0.5; cursor: default; }
</style>
