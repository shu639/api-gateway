import http from './http'
import type { ApiKey, ApiKeyCreate, ApiKeyRequest, ApiResponse } from './types'

export async function listApiKeys(): Promise<ApiKey[]> {
  const response = await http.get<ApiResponse<ApiKey[]>>('/keys')
  return response.data.data
}

export async function createApiKey(request: ApiKeyRequest): Promise<ApiKeyCreate> {
  const response = await http.post<ApiResponse<ApiKeyCreate>>('/keys', request)
  return response.data.data
}

export async function updateApiKey(id: number, request: ApiKeyRequest): Promise<ApiKey> {
  const response = await http.put<ApiResponse<ApiKey>>(`/keys/${id}`, request)
  return response.data.data
}

export async function deleteApiKey(id: number): Promise<void> {
  await http.delete(`/keys/${id}`)
}

export async function setApiKeyEnabled(id: number, enabled: boolean): Promise<ApiKey> {
  const response = await http.patch<ApiResponse<ApiKey>>(
    `/keys/${id}/enabled`,
    null,
    { params: { enabled } }
  )
  return response.data.data
}
