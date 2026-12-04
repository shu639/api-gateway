import http from './http'
import type { ApiResponse, MetricsHistory, MetricsOverview, RouteMetrics } from './types'

export async function getMetricsOverview(): Promise<MetricsOverview> {
  const response = await http.get<ApiResponse<MetricsOverview>>('/metrics/overview')
  return response.data.data
}

export async function getRouteMetrics(): Promise<RouteMetrics[]> {
  const response = await http.get<ApiResponse<RouteMetrics[]>>('/metrics/routes')
  return response.data.data
}

export async function getMetricsHistory(minutes = 60): Promise<MetricsHistory[]> {
  const response = await http.get<ApiResponse<MetricsHistory[]>>('/metrics/history', {
    params: { routeId: 0, minutes }
  })
  return response.data.data
}
