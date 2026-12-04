import http from './http'
import type { ApiResponse, GatewayRoute, RouteRequest } from './types'

export async function listRoutes(): Promise<GatewayRoute[]> {
  const response = await http.get<ApiResponse<GatewayRoute[]>>('/routes')
  return response.data.data
}

export async function createRoute(request: RouteRequest): Promise<GatewayRoute> {
  const response = await http.post<ApiResponse<GatewayRoute>>('/routes', request)
  return response.data.data
}

export async function updateRoute(id: number, request: RouteRequest): Promise<GatewayRoute> {
  const response = await http.put<ApiResponse<GatewayRoute>>(`/routes/${id}`, request)
  return response.data.data
}

export async function deleteRoute(id: number): Promise<void> {
  await http.delete(`/routes/${id}`)
}

export async function setRouteEnabled(id: number, enabled: boolean): Promise<GatewayRoute> {
  const response = await http.patch<ApiResponse<GatewayRoute>>(
    `/routes/${id}/enabled`,
    null,
    { params: { enabled } }
  )
  return response.data.data
}
