import axios from 'axios'
import { ElMessage } from 'element-plus'

const http = axios.create({
  baseURL: '/admin/api',
  timeout: 10000
})

http.interceptors.request.use((config) => {
  const token = localStorage.getItem('adminToken')
  if (token && !config.headers['X-Admin-Token']) {
    config.headers['X-Admin-Token'] = token
  }
  return config
})

http.interceptors.response.use(
  (response) => response,
  (error) => {
    const status = error.response?.status
    if (status === 401) {
      localStorage.removeItem('adminToken')
      if (!window.location.hash.startsWith('#/login')) {
        window.location.hash = '#/login'
      }
    } else {
      const message = error.response?.data?.message ?? error.message ?? '请求失败'
      ElMessage.error(message)
    }
    return Promise.reject(error)
  }
)

export default http
