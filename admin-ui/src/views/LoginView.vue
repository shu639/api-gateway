<template>
  <div class="login-page">
    <el-card class="login-card">
      <h2>API Gateway 管理台</h2>
      <p class="hint">输入管理令牌（开发默认 admin-secret）</p>
      <el-input
        v-model="token"
        type="password"
        show-password
        placeholder="X-Admin-Token"
        @keyup.enter="submit"
      />
      <el-button
        type="primary"
        class="login-button"
        :loading="loading"
        @click="submit"
      >
        登录
      </el-button>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '../stores/auth'

const router = useRouter()
const auth = useAuthStore()
const token = ref(localStorage.getItem('adminToken') ?? '')
const loading = ref(false)

async function submit() {
  const value = token.value.trim()
  if (!value) {
    ElMessage.warning('请输入管理令牌')
    return
  }
  loading.value = true
  try {
    const ok = await auth.verifyToken(value)
    if (ok) {
      ElMessage.success('登录成功')
      router.push('/dashboard')
    } else {
      ElMessage.error('令牌无效')
    }
  } catch {
    ElMessage.error('令牌校验失败')
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #0f172a, #1e3a8a);
}

.login-card {
  width: 380px;
  padding: 12px 8px;
}

h2 {
  margin: 0 0 8px;
}

.hint {
  color: #64748b;
  font-size: 13px;
  margin-bottom: 18px;
}

.login-button {
  width: 100%;
  margin-top: 18px;
}
</style>
