<template>
  <div>
    <div class="page-header">
      <h2>API Key</h2>
      <el-button type="primary" @click="openCreate">创建 Key</el-button>
    </div>

    <el-card shadow="never">
      <el-table v-loading="loading" :data="keys" size="small">
        <el-table-column prop="name" label="名称" min-width="120" />
        <el-table-column prop="keyPrefix" label="前缀" width="160" />
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-switch v-model="row.enabled" @change="toggle(row, row.enabled)" />
          </template>
        </el-table-column>
        <el-table-column label="过期时间" width="170">
          <template #default="{ row }">
            {{ row.expiresAt ? dayjs(row.expiresAt).format('YYYY-MM-DD HH:mm') : '永不过期' }}
          </template>
        </el-table-column>
        <el-table-column label="限流覆盖" width="110">
          <template #default="{ row }">
            {{ row.rateLimitQps > 0 ? `${row.rateLimitQps}/${row.rateLimitBurst}` : '继承路由' }}
          </template>
        </el-table-column>
        <el-table-column label="创建时间" width="170">
          <template #default="{ row }">
            {{ dayjs(row.createdAt).format('YYYY-MM-DD HH:mm') }}
          </template>
        </el-table-column>
        <el-table-column label="操作" width="140" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="danger" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!loading && keys.length === 0" description="暂无 API Key" />
    </el-card>

    <el-dialog
      v-model="dialogVisible"
      :title="editingId ? '编辑 API Key' : '创建 API Key'"
      width="520px"
      destroy-on-close
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="110px">
        <el-form-item label="名称" prop="name">
          <el-input v-model="form.name" placeholder="例如 内部服务调用" />
        </el-form-item>
        <el-form-item label="启用">
          <el-switch v-model="form.enabled" />
        </el-form-item>
        <el-form-item label="过期时间">
          <el-date-picker
            v-model="form.expiresAt"
            type="datetime"
            value-format="YYYY-MM-DDTHH:mm:ss"
            placeholder="留空表示永不过期"
            class="full-width"
          />
        </el-form-item>
        <el-form-item label="QPS 覆盖">
          <el-input-number v-model="form.rateLimitQps" :min="0" :max="100000" />
          <span class="form-hint">0 表示继承路由策略</span>
        </el-form-item>
        <el-form-item label="Burst 覆盖">
          <el-input-number v-model="form.rateLimitBurst" :min="0" :max="100000" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="plaintextVisible" title="请保存新的 API Key" width="560px">
      <el-alert
        type="warning"
        :closable="false"
        title="密钥只在创建时展示一次，关闭后将无法再次查看。"
        class="plaintext-alert"
      />
      <el-input v-model="plaintext" readonly>
        <template #append>
          <el-button @click="copyPlaintext">复制</el-button>
        </template>
      </el-input>
      <template #footer>
        <el-button type="primary" @click="plaintextVisible = false">我已保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import dayjs from 'dayjs'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import {
  createApiKey,
  deleteApiKey,
  listApiKeys,
  setApiKeyEnabled,
  updateApiKey
} from '../api/keys'
import type { ApiKey, ApiKeyRequest } from '../api/types'

const keys = ref<ApiKey[]>([])
const loading = ref(false)
const saving = ref(false)
const dialogVisible = ref(false)
const plaintextVisible = ref(false)
const plaintext = ref('')
const editingId = ref<number | null>(null)
const formRef = ref<FormInstance>()

interface ApiKeyForm {
  name: string
  enabled: boolean
  expiresAt?: string
  rateLimitQps: number
  rateLimitBurst: number
}

function emptyForm(): ApiKeyForm {
  return {
    name: '',
    enabled: true,
    expiresAt: undefined,
    rateLimitQps: 0,
    rateLimitBurst: 0
  }
}

const form = reactive<ApiKeyForm>(emptyForm())

const rules: FormRules = {
  name: [{ required: true, message: '请输入 Key 名称', trigger: 'blur' }]
}

async function load() {
  loading.value = true
  try {
    keys.value = await listApiKeys()
  } finally {
    loading.value = false
  }
}

function openCreate() {
  editingId.value = null
  Object.assign(form, emptyForm())
  dialogVisible.value = true
}

function openEdit(key: ApiKey) {
  editingId.value = key.id
  Object.assign(form, {
    name: key.name,
    enabled: key.enabled,
    expiresAt: key.expiresAt ?? undefined,
    rateLimitQps: key.rateLimitQps,
    rateLimitBurst: key.rateLimitBurst
  })
  dialogVisible.value = true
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
  saving.value = true
  try {
    const payload: ApiKeyRequest = {
      ...form,
      expiresAt: form.expiresAt?.trim() || null
    }
    if (editingId.value) {
      await updateApiKey(editingId.value, payload)
      ElMessage.success('已更新')
    } else {
      const created = await createApiKey(payload)
      plaintext.value = created.plaintextKey
      plaintextVisible.value = true
      ElMessage.success('已创建')
    }
    dialogVisible.value = false
    await load()
  } finally {
    saving.value = false
  }
}

async function remove(key: ApiKey) {
  try {
    await ElMessageBox.confirm(`确定删除 API Key「${key.name}」？`, '删除确认', {
      type: 'warning'
    })
  } catch {
    return
  }
  await deleteApiKey(key.id)
  ElMessage.success('已删除')
  await load()
}

async function toggle(key: ApiKey, enabled: boolean) {
  try {
    await setApiKeyEnabled(key.id, enabled)
    ElMessage.success(enabled ? '已启用' : '已禁用')
  } catch {
    await load()
  }
}

async function copyPlaintext() {
  try {
    await navigator.clipboard.writeText(plaintext.value)
    ElMessage.success('已复制')
  } catch {
    ElMessage.warning('复制失败，请手动选择复制')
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

.full-width {
  width: 100%;
}

.form-hint {
  margin-left: 10px;
  color: #94a3b8;
  font-size: 12px;
}

.plaintext-alert {
  margin-bottom: 14px;
}
</style>
