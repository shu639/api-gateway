<template>
  <div>
    <div class="page-header">
      <h2>熔断状态</h2>
      <el-button @click="load">刷新</el-button>
    </div>

    <el-card shadow="never">
      <el-table v-loading="loading" :data="breakers" size="small">
        <el-table-column prop="routeName" label="路由" min-width="140" />
        <el-table-column prop="routeId" label="路由 ID" width="90" />
        <el-table-column label="状态" width="110">
          <template #default="{ row }">
            <el-tag :type="stateType(row.state)" size="small">
              {{ stateLabel(row.state) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="windowSize" label="窗口" width="80" />
        <el-table-column prop="minCalls" label="最少调用" width="100" />
        <el-table-column label="失败率阈值" width="110">
          <template #default="{ row }">{{ row.failureRateThreshold }}%</template>
        </el-table-column>
        <el-table-column label="样本/失败" width="110">
          <template #default="{ row }">{{ row.totalCalls }} / {{ row.failures }}</template>
        </el-table-column>
        <el-table-column label="剩余打开时间" width="130">
          <template #default="{ row }">
            {{ row.retryAfterMs > 0 ? `${Math.ceil(row.retryAfterMs / 1000)}s` : '-' }}
          </template>
        </el-table-column>
        <el-table-column label="操作" width="110" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="reset(row)">重置</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!loading && breakers.length === 0" description="暂无启用熔断的路由" />
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { listCircuitBreakers, resetCircuitBreaker } from '../api/breakers'
import type { CircuitBreaker } from '../api/types'

const breakers = ref<CircuitBreaker[]>([])
const loading = ref(false)

function stateType(state: string): 'success' | 'warning' | 'danger' | 'info' {
  switch (state) {
    case 'CLOSED':
      return 'success'
    case 'HALF_OPEN':
      return 'warning'
    case 'OPEN':
      return 'danger'
    default:
      return 'info'
  }
}

function stateLabel(state: string): string {
  switch (state) {
    case 'CLOSED':
      return '关闭'
    case 'HALF_OPEN':
      return '半开'
    case 'OPEN':
      return '打开'
    default:
      return state
  }
}

async function load() {
  loading.value = true
  try {
    breakers.value = await listCircuitBreakers()
  } finally {
    loading.value = false
  }
}

async function reset(breaker: CircuitBreaker) {
  try {
    await ElMessageBox.confirm(
      `确定重置路由「${breaker.routeName}」的熔断器？`,
      '重置确认',
      { type: 'warning' }
    )
  } catch {
    return
  }
  await resetCircuitBreaker(breaker.routeId)
  ElMessage.success('熔断器已重置')
  await load()
}

onMounted(load)
</script>

<style scoped>
.page-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 16px;
}

h2 {
  margin: 0;
}
</style>
