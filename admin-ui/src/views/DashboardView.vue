<template>
  <div class="dashboard">
    <el-row :gutter="16" class="cards">
      <el-col :xs="24" :sm="12" :lg="6">
        <el-card shadow="hover">
          <div class="metric-label">实时 QPS（10s）</div>
          <div class="metric-value">{{ overview.qps.toFixed(2) }}</div>
        </el-card>
      </el-col>
      <el-col :xs="24" :sm="12" :lg="6">
        <el-card shadow="hover">
          <div class="metric-label">当前分钟请求</div>
          <div class="metric-value">{{ overview.requests }}</div>
        </el-card>
      </el-col>
      <el-col :xs="24" :sm="12" :lg="6">
        <el-card shadow="hover">
          <div class="metric-label">错误率</div>
          <div class="metric-value">{{ (overview.errorRate * 100).toFixed(2) }}%</div>
        </el-card>
      </el-col>
      <el-col :xs="24" :sm="12" :lg="6">
        <el-card shadow="hover">
          <div class="metric-label">P95 延迟</div>
          <div class="metric-value">{{ overview.p95Ms }} ms</div>
        </el-card>
      </el-col>
    </el-row>

    <el-card class="chart-card" shadow="never">
      <template #header>
        <div class="card-header">
          <span>最近 60 分钟指标</span>
          <el-tag type="info" effect="plain">活跃路由 {{ overview.activeRoutes }}</el-tag>
        </div>
      </template>
      <div ref="chartRef" class="chart"></div>
    </el-card>

    <el-card shadow="never">
      <template #header>
        <div class="card-header">
          <span>分路由指标（当前分钟）</span>
          <el-button link type="primary" @click="load">刷新</el-button>
        </div>
      </template>
      <el-table :data="routeMetrics" size="small">
        <el-table-column prop="routeName" label="路由" min-width="140" />
        <el-table-column prop="qps" label="QPS" width="90">
          <template #default="{ row }">{{ row.qps.toFixed(2) }}</template>
        </el-table-column>
        <el-table-column prop="requests" label="请求数" width="90" />
        <el-table-column prop="errors" label="错误数" width="90" />
        <el-table-column label="错误率" width="100">
          <template #default="{ row }">{{ (row.errorRate * 100).toFixed(2) }}%</template>
        </el-table-column>
        <el-table-column prop="avgLatencyMs" label="平均延迟" width="100">
          <template #default="{ row }">{{ row.avgLatencyMs }} ms</template>
        </el-table-column>
        <el-table-column prop="p95Ms" label="P95" width="90">
          <template #default="{ row }">{{ row.p95Ms }} ms</template>
        </el-table-column>
      </el-table>
      <el-empty v-if="routeMetrics.length === 0" description="暂无路由指标" />
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { nextTick, onMounted, onUnmounted, ref } from 'vue'
import * as echarts from 'echarts'
import dayjs from 'dayjs'
import { getMetricsHistory, getMetricsOverview, getRouteMetrics } from '../api/metrics'
import type { MetricsHistory, MetricsOverview, RouteMetrics } from '../api/types'

const overview = ref<MetricsOverview>({
  qps: 0,
  requests: 0,
  errors: 0,
  errorRate: 0,
  avgLatencyMs: 0,
  p50Ms: 0,
  p95Ms: 0,
  p99Ms: 0,
  activeRoutes: 0,
  uptimeSeconds: 0,
  timestamp: ''
})
const routeMetrics = ref<RouteMetrics[]>([])
const history = ref<MetricsHistory[]>([])
const chartRef = ref<HTMLDivElement | null>(null)

let chart: echarts.ECharts | null = null
let timer: number | undefined

async function load() {
  const [nextOverview, nextRoutes, nextHistory] = await Promise.all([
    getMetricsOverview(),
    getRouteMetrics(),
    getMetricsHistory(60)
  ])
  overview.value = nextOverview
  routeMetrics.value = nextRoutes
  history.value = nextHistory
  renderChart()
}

function renderChart() {
  if (!chartRef.value) {
    return
  }
  if (!chart) {
    chart = echarts.init(chartRef.value)
  }
  chart.setOption(
    {
      tooltip: { trigger: 'axis' },
      legend: { data: ['请求数', 'P95 延迟'] },
      grid: { left: 48, right: 56, top: 40, bottom: 32 },
      xAxis: {
        type: 'category',
        data: history.value.map((item) => dayjs(item.minuteStart).format('HH:mm'))
      },
      yAxis: [
        { type: 'value', name: '请求数' },
        { type: 'value', name: 'ms' }
      ],
      series: [
        {
          name: '请求数',
          type: 'line',
          smooth: true,
          symbol: 'none',
          areaStyle: { opacity: 0.12 },
          data: history.value.map((item) => item.requestCount)
        },
        {
          name: 'P95 延迟',
          type: 'line',
          smooth: true,
          symbol: 'none',
          yAxisIndex: 1,
          data: history.value.map((item) => item.p95Ms)
        }
      ]
    },
    true
  )
}

function resizeChart() {
  chart?.resize()
}

onMounted(async () => {
  await nextTick()
  try {
    await load()
  } catch {
    // The HTTP interceptor already reports the error to the user.
  }
  timer = window.setInterval(() => {
    load().catch(() => undefined)
  }, 5000)
  window.addEventListener('resize', resizeChart)
})

onUnmounted(() => {
  if (timer) {
    window.clearInterval(timer)
  }
  window.removeEventListener('resize', resizeChart)
  chart?.dispose()
  chart = null
})
</script>

<style scoped>
.cards {
  margin-bottom: 8px;
}

.metric-label {
  color: #64748b;
  font-size: 13px;
}

.metric-value {
  margin-top: 8px;
  font-size: 28px;
  font-weight: 700;
  color: #0f172a;
}

.chart-card {
  margin: 16px 0;
}

.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.chart {
  width: 100%;
  height: 320px;
}
</style>
