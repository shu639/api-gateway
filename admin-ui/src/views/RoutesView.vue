<template>
  <div>
    <div class="page-header">
      <h2>路由管理</h2>
      <el-button type="primary" @click="openCreate">新增路由</el-button>
    </div>

    <el-card shadow="never">
      <el-table v-loading="loading" :data="routes" size="small">
        <el-table-column prop="name" label="名称" min-width="120" />
        <el-table-column prop="pathPattern" label="路径" min-width="180" />
        <el-table-column prop="method" label="方法" width="90" />
        <el-table-column label="上游" min-width="220">
          <template #default="{ row }">
            <el-tag
              v-for="upstream in row.upstreams"
              :key="upstream.id ?? upstream.url"
              size="small"
              class="upstream-tag"
            >
              {{ upstream.url }} ({{ upstream.weight }})
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="鉴权" width="80">
          <template #default="{ row }">
            <el-tag :type="row.authRequired ? 'warning' : 'info'" size="small">
              {{ row.authRequired ? '需要' : '公开' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="限流" width="110">
          <template #default="{ row }">
            {{ row.rateLimitQps > 0 ? `${row.rateLimitQps}/${row.rateLimitBurst}` : '-' }}
          </template>
        </el-table-column>
        <el-table-column label="熔断" width="80">
          <template #default="{ row }">
            <el-tag :type="row.circuitBreakerEnabled ? 'success' : 'info'" size="small">
              {{ row.circuitBreakerEnabled ? '启用' : '关闭' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="启用" width="90">
          <template #default="{ row }">
            <el-switch v-model="row.enabled" @change="toggle(row, row.enabled)" />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="140" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="danger" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!loading && routes.length === 0" description="暂无路由" />
    </el-card>

    <el-dialog
      v-model="dialogVisible"
      :title="editingId ? '编辑路由' : '新增路由'"
      width="760px"
      destroy-on-close
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="130px">
        <el-form-item label="名称" prop="name">
          <el-input v-model="form.name" placeholder="例如 user-service" />
        </el-form-item>
        <el-form-item label="路径模式" prop="pathPattern">
          <el-input v-model="form.pathPattern" placeholder="/api/users/**" />
        </el-form-item>
        <el-form-item label="HTTP 方法">
          <el-select v-model="form.method" class="full-width">
            <el-option v-for="method in methods" :key="method" :label="method" :value="method" />
          </el-select>
        </el-form-item>
        <el-form-item label="剥离前缀">
          <el-input v-model="form.stripPrefix" placeholder="例如 /api，可留空" />
        </el-form-item>

        <el-divider content-position="left">转发配置</el-divider>
        <el-form-item label="超时 (ms)">
          <el-input-number v-model="form.timeoutMs" :min="100" :max="60000" />
        </el-form-item>
        <el-form-item label="重试次数">
          <el-input-number v-model="form.retryCount" :min="0" :max="3" />
        </el-form-item>
        <el-form-item label="需要鉴权">
          <el-switch v-model="form.authRequired" />
        </el-form-item>
        <el-form-item label="启用路由">
          <el-switch v-model="form.enabled" />
        </el-form-item>

        <el-divider content-position="left">限流配置</el-divider>
        <el-form-item label="QPS">
          <el-input-number v-model="form.rateLimitQps" :min="0" :max="100000" />
          <span class="form-hint">0 表示不限流</span>
        </el-form-item>
        <el-form-item label="Burst">
          <el-input-number v-model="form.rateLimitBurst" :min="0" :max="100000" />
        </el-form-item>

        <el-divider content-position="left">熔断配置</el-divider>
        <el-form-item label="启用熔断">
          <el-switch v-model="form.circuitBreakerEnabled" />
        </el-form-item>
        <template v-if="form.circuitBreakerEnabled">
          <el-form-item label="窗口大小">
            <el-input-number v-model="form.circuitBreakerWindowSize" :min="1" :max="1000" />
          </el-form-item>
          <el-form-item label="最少调用数">
            <el-input-number v-model="form.circuitBreakerMinCalls" :min="1" :max="10000" />
          </el-form-item>
          <el-form-item label="失败率阈值 (%)">
            <el-input-number v-model="form.circuitBreakerFailureRate" :min="1" :max="100" />
          </el-form-item>
          <el-form-item label="打开时长 (ms)">
            <el-input-number v-model="form.circuitBreakerOpenMs" :min="100" :max="600000" />
          </el-form-item>
        </template>

        <el-divider content-position="left">上游列表</el-divider>
        <div v-for="(upstream, index) in form.upstreams" :key="index" class="upstream-row">
          <el-input v-model="upstream.url" placeholder="http://127.0.0.1:8081" />
          <el-input-number v-model="upstream.weight" :min="1" :max="100" />
          <el-switch v-model="upstream.enabled" />
          <el-button link type="danger" @click="removeUpstream(index)">删除</el-button>
        </div>
        <el-button link type="primary" @click="addUpstream">+ 添加上游</el-button>
      </el-form>

      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import {
  createRoute,
  deleteRoute,
  listRoutes,
  setRouteEnabled,
  updateRoute
} from '../api/routes'
import type { GatewayRoute, RouteMethod, RouteRequest } from '../api/types'

const methods: RouteMethod[] = ['ALL', 'GET', 'POST', 'PUT', 'PATCH', 'DELETE', 'HEAD', 'OPTIONS']

const routes = ref<GatewayRoute[]>([])
const loading = ref(false)
const saving = ref(false)
const dialogVisible = ref(false)
const editingId = ref<number | null>(null)
const formRef = ref<FormInstance>()

function emptyForm(): RouteRequest {
  return {
    name: '',
    pathPattern: '',
    method: 'ALL',
    stripPrefix: null,
    authRequired: false,
    timeoutMs: 3000,
    retryCount: 0,
    rateLimitQps: 0,
    rateLimitBurst: 0,
    circuitBreakerEnabled: false,
    circuitBreakerWindowSize: 20,
    circuitBreakerMinCalls: 10,
    circuitBreakerFailureRate: 50,
    circuitBreakerOpenMs: 10000,
    upstreams: [{ url: '', weight: 1, enabled: true }],
    enabled: true
  }
}

const form = reactive<RouteRequest>(emptyForm())

const rules: FormRules = {
  name: [{ required: true, message: '请输入路由名称', trigger: 'blur' }],
  pathPattern: [
    { required: true, message: '请输入路径模式', trigger: 'blur' },
    { pattern: /^\/.*/, message: '路径必须以 / 开头', trigger: 'blur' }
  ]
}

async function load() {
  loading.value = true
  try {
    routes.value = await listRoutes()
  } finally {
    loading.value = false
  }
}

function openCreate() {
  editingId.value = null
  Object.assign(form, emptyForm())
  dialogVisible.value = true
}

function openEdit(route: GatewayRoute) {
  editingId.value = route.id
  Object.assign(form, {
    name: route.name,
    pathPattern: route.pathPattern,
    method: route.method as RouteMethod,
    stripPrefix: route.stripPrefix,
    authRequired: route.authRequired,
    timeoutMs: route.timeoutMs,
    retryCount: route.retryCount,
    rateLimitQps: route.rateLimitQps,
    rateLimitBurst: route.rateLimitBurst,
    circuitBreakerEnabled: route.circuitBreakerEnabled,
    circuitBreakerWindowSize: route.circuitBreakerWindowSize,
    circuitBreakerMinCalls: route.circuitBreakerMinCalls,
    circuitBreakerFailureRate: route.circuitBreakerFailureRate,
    circuitBreakerOpenMs: route.circuitBreakerOpenMs,
    upstreams: route.upstreams.map((upstream) => ({
      url: upstream.url,
      weight: upstream.weight,
      enabled: upstream.enabled
    })),
    enabled: route.enabled
  })
  dialogVisible.value = true
}

function addUpstream() {
  form.upstreams.push({ url: '', weight: 1, enabled: true })
}

function removeUpstream(index: number) {
  form.upstreams.splice(index, 1)
}

async function save() {
  if (!formRef.value) {
    return
  }
  try {
    await formRef.value.validate()
  } catch {
    return
  }
  if (form.upstreams.length === 0 || form.upstreams.some((upstream) => !upstream.url.trim())) {
    ElMessage.warning('请至少配置一个上游，且 URL 不能为空')
    return
  }
  saving.value = true
  try {
    const payload: RouteRequest = {
      ...form,
      stripPrefix: form.stripPrefix?.trim() || null,
      upstreams: form.upstreams.map((upstream) => ({
        url: upstream.url.trim(),
        weight: upstream.weight,
        enabled: upstream.enabled
      }))
    }
    if (editingId.value) {
      await updateRoute(editingId.value, payload)
    } else {
      await createRoute(payload)
    }
    ElMessage.success('保存成功')
    dialogVisible.value = false
    await load()
  } finally {
    saving.value = false
  }
}

async function remove(route: GatewayRoute) {
  try {
    await ElMessageBox.confirm(`确定删除路由「${route.name}」？`, '删除确认', {
      type: 'warning'
    })
  } catch {
    return
  }
  await deleteRoute(route.id)
  ElMessage.success('已删除')
  await load()
}

async function toggle(route: GatewayRoute, enabled: boolean) {
  try {
    await setRouteEnabled(route.id, enabled)
    ElMessage.success(enabled ? '路由已启用' : '路由已禁用')
  } catch {
    await load()
  }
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

.upstream-tag {
  margin: 2px 4px 2px 0;
}

.full-width {
  width: 100%;
}

.form-hint {
  margin-left: 10px;
  color: #94a3b8;
  font-size: 12px;
}

.upstream-row {
  display: grid;
  grid-template-columns: 1fr 120px 60px 60px;
  gap: 8px;
  align-items: center;
  margin-bottom: 8px;
}
</style>
