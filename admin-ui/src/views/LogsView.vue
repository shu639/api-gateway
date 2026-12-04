<template>
  <div>
    <div class="page-header">
      <h2>访问日志</h2>
      <el-button @click="load">刷新</el-button>
    </div>

    <el-card shadow="never" class="filter-card">
      <div class="filters">
        <el-input-number v-model="filters.routeId" :min="0" placeholder="路由 ID" />
        <el-input-number v-model="filters.status" :min="100" :max="599" placeholder="状态码" />
        <el-date-picker
          v-model="filters.from"
          type="datetime"
          value-format="YYYY-MM-DDTHH:mm:ss"
          placeholder="开始时间"
        />
        <el-date-picker
          v-model="filters.to"
          type="datetime"
          value-format="YYYY-MM-DDTHH:mm:ss"
          placeholder="结束时间"
        />
        <el-button type="primary" @click="search">查询</el-button>
        <el-button @click="reset">重置</el-button>
      </div>
    </el-card>

    <el-card shadow="never">
      <el-table v-loading="loading" :data="logs" size="small">
        <el-table-column label="时间" width="170">
          <template #default="{ row }">
            {{ dayjs(row.createdAt).format('YYYY-MM-DD HH:mm:ss') }}
          </template>
        </el-table-column>
        <el-table-column prop="traceId" label="Trace" width="150" show-overflow-tooltip />
        <el-table-column prop="routeId" label="路由" width="70" />
        <el-table-column prop="apiKeyId" label="Key" width="70" />
        <el-table-column label="请求" min-width="220">
          <template #default="{ row }">
            {{ row.method }} {{ row.requestPath }}{{ row.queryString ? `?${row.queryString}` : '' }}
          </template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="statusType(row.httpStatus)" size="small">
              {{ row.httpStatus }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="耗时" width="90">
          <template #default="{ row }">{{ row.latencyMs }} ms</template>
        </el-table-column>
        <el-table-column prop="clientIp" label="客户端" width="120" />
        <el-table-column prop="errorMessage" label="错误" min-width="140" show-overflow-tooltip />
      </el-table>
      <el-empty v-if="!loading && logs.length === 0" description="暂无访问日志" />

      <div class="pagination">
        <el-pagination
          v-model:current-page="page"
          v-model:page-size="size"
          :total="total"
          :page-sizes="[10, 20, 50, 100]"
          layout="total, sizes, prev, pager, next"
          @current-change="load"
          @size-change="handleSizeChange"
        />
      </div>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import dayjs from 'dayjs'
import { queryAccessLogs } from '../api/logs'
import type { AccessLog } from '../api/types'

const logs = ref<AccessLog[]>([])
const loading = ref(false)
const total = ref(0)
const page = ref(1)
const size = ref(20)

const filters = reactive<{
  routeId?: number
  status?: number
  from?: string
  to?: string
}>({
  routeId: undefined,
  status: undefined,
  from: undefined,
  to: undefined
})

function statusType(status: number): 'success' | 'warning' | 'danger' {
  if (status >= 500) {
    return 'danger'
  }
  if (status >= 400) {
    return 'warning'
  }
  return 'success'
}

async function load() {
  loading.value = true
  try {
    const result = await queryAccessLogs({
      routeId: filters.routeId,
      status: filters.status,
      from: filters.from,
      to: filters.to,
      page: page.value,
      size: size.value
    })
    logs.value = result.records
    total.value = result.total
  } finally {
    loading.value = false
  }
}

function search() {
  page.value = 1
  load()
}

function reset() {
  filters.routeId = undefined
  filters.status = undefined
  filters.from = undefined
  filters.to = undefined
  page.value = 1
  load()
}

function handleSizeChange() {
  page.value = 1
  load()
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

.filter-card {
  margin-bottom: 16px;
}

.filters {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  align-items: center;
}

.pagination {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}
</style>
