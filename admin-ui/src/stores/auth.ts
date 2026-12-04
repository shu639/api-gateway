import { defineStore } from 'pinia'
import http from '../api/http'
import type { ApiResponse } from '../api/types'

interface VerifyResponse {
  authenticated: boolean
}

export const useAuthStore = defineStore('auth', {
  state: () => ({
    token: localStorage.getItem('adminToken') ?? ''
  }),
  actions: {
    async verifyToken(token: string): Promise<boolean> {
      const response = await http.get<ApiResponse<VerifyResponse>>('/auth/verify', {
        headers: { 'X-Admin-Token': token }
      })
      if (response.data.code === 'OK') {
        this.token = token
        localStorage.setItem('adminToken', token)
        return true
      }
      return false
    },
    logout() {
      this.token = ''
      localStorage.removeItem('adminToken')
    }
  }
})
