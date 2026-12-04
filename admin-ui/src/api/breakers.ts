import http from './http'
import type { ApiResponse, CircuitBreaker } from './types'

export async function listCircuitBreakers(): Promise<CircuitBreaker[]> {
  const response = await http.get<ApiResponse<CircuitBreaker[]>>('/breakers')
  return response.data.data
}

export async function resetCircuitBreaker(routeId: number): Promise<CircuitBreaker> {
  const response = await http.post<ApiResponse<CircuitBreaker>>(`/breakers/${routeId}/reset`)
  return response.data.data
}
