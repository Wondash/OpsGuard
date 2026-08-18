<template>
  <div class="dashboard">
    <!-- 顶部标题 -->
    <header class="header">
      <div class="title">OpsGuard · 告警智能研判与处置平台</div>
      <div class="subtitle">AIOps Alert Analytics &amp; Disposition</div>
      <div class="conn-status" :class="{ on: sseConnected }">
        {{ sseConnected ? '实时推送已连接' : '实时推送断开，重连中…' }}
      </div>
    </header>

    <!-- 统计卡片 -->
    <section class="cards">
      <div class="card" v-for="c in statCards" :key="c.label">
        <div class="card-num">{{ c.value }}</div>
        <div class="card-label">{{ c.label }}</div>
      </div>
    </section>

    <!-- 图表区 -->
    <section class="charts">
      <div class="chart-box">
        <div class="chart-title">告警类型分布</div>
        <div ref="pieRef" class="chart"></div>
      </div>
      <div class="chart-box wide">
        <div class="chart-title">告警时序趋势（近 N 条）</div>
        <div ref="lineRef" class="chart"></div>
      </div>
    </section>

    <!-- 实时告警列表 -->
    <section class="list">
      <div class="list-header">实时告警工单（单击查看详情）</div>
      <div class="list-body">
        <table>
          <thead>
            <tr>
              <th>时间</th><th>服务</th><th>类型</th><th>级别</th>
              <th>状态</th><th>处置</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="r in records" :key="r.id" @click="showDetail(r)">
              <td>{{ fmtTime(r.event) }}</td>
              <td>{{ r.event.serviceName }}</td>
              <td>{{ r.classification ? cn(r.classification.type) : '—' }}</td>
              <td>
                <span v-if="r.classification"
                      :class="['sev', 'sev-' + r.classification.severity]">
                  {{ r.classification.severity }}
                </span>
                <span v-else>—</span>
              </td>
              <td>{{ r.status }}</td>
              <td>{{ r.advice ? (r.advice.needsApproval ? '需审批' : '低危') : '—' }}</td>
            </tr>
            <tr v-if="records.length === 0">
              <td colspan="6" class="empty">暂无告警，等待实时推送…</td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>

    <!-- 详情弹窗 -->
    <div v-if="active" class="modal-mask" @click.self="active = null">
      <div class="modal">
        <div class="modal-title">工单详情 · {{ active.id?.slice(0, 8) }}</div>
        <pre class="modal-body">{{ activeDetail }}</pre>
        <button class="modal-close" @click="active = null">关闭</button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, onBeforeUnmount, nextTick } from 'vue'
import * as echarts from 'echarts'

// ===== 状态 =====
const records = ref([])          // 工单列表（最新在前）
const sseConnected = ref(false)
const active = ref(null)
const activeDetail = ref('')

const pieRef = ref(null)
const lineRef = ref(null)
let pieChart = null
let lineChart = null
let sseSource = null

// ===== 统计卡片 =====
const statCards = reactive([
  { label: '工单总数', value: 0 },
  { label: '待处置', value: 0 },
  { label: '需人工审批', value: 0 },
  { label: '已升级人工', value: 0 },
])

// 分类中文映射（与后端 AlertType 对应）
const TYPE_CN = {
  RESOURCE_EXHAUSTION: '资源耗尽',
  SERVICE_UNAVAILABLE: '服务不可用',
  MIDDLEWARE_FAULT: '中间件故障',
  NETWORK_ANOMALY: '网络异常',
  SECURITY_EVENT: '安全事件',
  DATA_ANOMALY: '数据异常',
}

function cn(type) {
  return TYPE_CN[type] || type
}

function fmtTime(event) {
  if (!event || !event.timestamp) return '—'
  return new Date(event.timestamp).toLocaleTimeString('zh-CN', { hour12: false })
}

// ===== 图表 =====
function initCharts() {
  pieChart = echarts.init(pieRef.value)
  lineChart = echarts.init(lineRef.value)
  renderPie()
  renderLine()
}

function renderPie() {
  const counts = {}
  records.value.forEach((r) => {
    const t = r.classification ? r.classification.type : 'UNKNOWN'
    counts[t] = (counts[t] || 0) + 1
  })
  const data = Object.entries(counts).map(([name, value]) => ({
    name: cn(name), value,
  }))
  if (data.length === 0) {
    data.push({ name: '(暂无)', value: 1 })
  }
  pieChart.setOption({
    backgroundColor: 'transparent',
    tooltip: { trigger: 'item' },
    series: [{
      type: 'pie',
      radius: ['40%', '70%'],
      data,
      label: { color: '#d7e4ee', formatter: '{b}: {c}' },
      itemStyle: { borderColor: '#0b1e2d', borderWidth: 2 },
    }],
  }, true)
}

function renderLine() {
  // 近 20 条工单按时间排序，绘制趋势
  const recent = [...records.value]
    .slice(0, 20)
    .map((r) => ({ t: r.event?.timestamp, sev: r.classification?.severity }))
    .reverse()
  lineChart.setOption({
    backgroundColor: 'transparent',
    tooltip: { trigger: 'axis' },
    xAxis: {
      type: 'category',
      data: recent.map((x) => x.t ? new Date(x.t).toLocaleTimeString('zh-CN', { hour12: false }) : '—'),
      axisLabel: { color: '#8fa8bd' },
    },
    yAxis: {
      type: 'category',
      data: ['P0', 'P1', 'P2'],
      axisLabel: { color: '#8fa8bd' },
    },
    series: [{
      type: 'line',
      symbol: 'circle',
      data: recent.map((x) => x.sev || 'P2'),
      lineStyle: { color: '#2fb3ff' },
      itemStyle: { color: '#2fb3ff' },
    }],
  }, true)
}

function refreshCards() {
  statCards[0].value = records.value.length
  statCards[1].value = records.value.filter((r) =>
    ['RECEIVED', 'CLASSIFIED', 'DISPOSAL_PENDING', 'APPROVED'].includes(r.status)).length
  statCards[2].value = records.value.filter((r) => r.advice?.needsApproval).length
  statCards[3].value = records.value.filter((r) => r.status === 'MANUAL_ESCALATION').length
}

function onData(record) {
  // 新工单插到最前，保持列表最新
  records.value.unshift(record)
  refreshCards()
  renderPie()
  renderLine()
}

// ===== SSE：订阅后端实时告警推送 =====
function connectSse() {
  sseSource = new EventSource('/api/alerts/stream?limit=10')
  sseSource.onopen = () => { sseConnected.value = true }
  sseSource.onmessage = (ev) => {
    try {
      onData(JSON.parse(ev.data))
    } catch (e) { /* 忽略非 JSON */ }
  }
  sseSource.onerror = () => {
    sseConnected.value = false
    // 端到断线自动重连（EventSource 原生会重连）
  }
}

// ===== 详情 =====
function showDetail(r) {
  active.value = r
  activeDetail.value = JSON.stringify(r, null, 2)
}

// ===== 初始化 =====
async function loadHistory() {
  try {
    const res = await fetch('/api/alerts')
    if (res.ok) {
      const data = await res.json()
      records.value = data
      refreshCards()
      renderPie()
      renderLine()
    }
  } catch (e) { /* 后端未启动时静默 */ }
}

onMounted(async () => {
  await nextTick()
  initCharts()
  await loadHistory()
  connectSse()
  window.addEventListener('resize', resizeCharts)
})

onBeforeUnmount(() => {
  if (sseSource) sseSource.close()
  window.removeEventListener('resize', resizeCharts)
  if (pieChart) pieChart.dispose()
  if (lineChart) lineChart.dispose()
})

function resizeCharts() {
  pieChart && pieChart.resize()
  lineChart && lineChart.resize()
}
</script>

<style scoped>
.dashboard {
  min-height: 100%;
  padding: 20px 24px;
  display: flex;
  flex-direction: column;
  gap: 16px;
}

/* 顶栏 */
.header {
  display: flex;
  align-items: baseline;
  gap: 16px;
  padding-bottom: 10px;
  border-bottom: 1px solid rgba(120, 180, 220, 0.25);
}
.title { font-size: 24px; font-weight: 600; color: #e6f4ff; letter-spacing: 1px; }
.subtitle { font-size: 12px; color: #5f7b90; }
.conn-status { margin-left: auto; font-size: 12px; color: #ffb86b; }
.conn-status.on { color: #2fb3ff; }

/* 统计卡片 */
.cards { display: grid; grid-template-columns: repeat(4, 1fr); gap: 16px; }
.card {
  background: rgba(30, 58, 82, 0.6);
  border: 1px solid rgba(80, 150, 200, 0.25);
  border-radius: 8px;
  padding: 14px 18px;
}
.card-num { font-size: 30px; font-weight: 700; color: #5fd2ff; }
.card-label { font-size: 12px; color: #8fa8bd; margin-top: 4px; }

/* 图表 */
.charts { display: grid; grid-template-columns: 1fr 1.4fr; gap: 16px; }
.chart-box {
  background: rgba(30, 58, 82, 0.5);
  border: 1px solid rgba(80, 150, 200, 0.25);
  border-radius: 8px;
  padding: 12px;
}
.chart-title { font-size: 14px; color: #bfe3ff; margin-bottom: 8px; }
.chart { height: 260px; }

/* 列表 */
.list { background: rgba(30, 58, 82, 0.5); border: 1px solid rgba(80, 150, 200, 0.25); border-radius: 8px; }
.list-header { padding: 10px 14px; font-size: 14px; color: #bfe3ff; border-bottom: 1px solid rgba(80,150,200,0.15); }
table { width: 100%; border-collapse: collapse; font-size: 13px; }
th, td { padding: 8px 12px; text-align: left; border-bottom: 1px solid rgba(80, 150, 200, 0.08); }
th { color: #8fa8bd; font-weight: 500; }
tbody tr { cursor: pointer; }
tbody tr:hover { background: rgba(60, 120, 170, 0.15); }
.empty { text-align: center; color: #5f7b90; padding: 24px; }
.sev { display: inline-block; padding: 1px 8px; border-radius: 10px; font-size: 12px; }
.sev-P0 { background: rgba(255, 80, 80, 0.2); color: #ff8080; }
.sev-P1 { background: rgba(255, 170, 60, 0.2); color: #ffb14d; }
.sev-P2 { background: rgba(80, 200, 120, 0.2); color: #5fd2a0; }

/* 弹窗 */
.modal-mask { position: fixed; inset: 0; background: rgba(0,0,0,0.6); display: flex; align-items: center; justify-content: center; z-index: 10; }
.modal { background: #0f2638; border: 1px solid rgba(90, 160, 210, 0.4); border-radius: 10px; width: 680px; max-width: 90vw; max-height: 80vh; display: flex; flex-direction: column; }
.modal-title { padding: 14px 18px; color: #e6f4ff; border-bottom: 1px solid rgba(90,160,210,0.25); }
.modal-body { flex: 1; overflow: auto; padding: 16px 18px; font-size: 12px; line-height: 1.6; white-space: pre-wrap; color: #cfe6f5; }
.modal-close { margin: 12px 18px 18px auto; padding: 6px 18px; background: rgba(70, 150, 210, 0.25); border: 1px solid rgba(90,160,210,0.5); border-radius: 6px; color: #d7e4ee; cursor: pointer; }
</style>
