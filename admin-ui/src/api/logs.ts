import http from './http'
import type { AccessLog, ApiResponse, PageResult } from './types'

export interface LogQuery {
  routeId?: number
  status?: number
  apiKeyId?: number
  from?: string
  to?: string
  page: number
  size: number
}

export async function queryAccessLogs(query: LogQuery): Promise<PageResult<AccessLog>> {
  const params = {
    ...query,
    from: query.from || undefined,
    to: query.to || undefined
  }
  const response = await http.get<ApiResponse<PageResult<AccessLog>>>('/logs', {
    params
  })
  return response.data.data
}
