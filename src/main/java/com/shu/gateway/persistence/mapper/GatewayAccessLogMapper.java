package com.shu.gateway.persistence.mapper;

import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.shu.gateway.persistence.entity.GatewayAccessLog;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface GatewayAccessLogMapper extends BaseMapper<GatewayAccessLog> {

    @Insert("""
            <script>
            INSERT INTO gateway_access_log
            (trace_id, route_id, api_key_id, method, request_path, query_string, client_ip,
             http_status, upstream_http_status, latency_ms, upstream_latency_ms,
             request_bytes, response_bytes, error_message, created_at)
            VALUES
            <foreach collection="list" item="e" separator=",">
            (#{e.traceId}, #{e.routeId}, #{e.apiKeyId}, #{e.method}, #{e.requestPath},
             #{e.queryString}, #{e.clientIp}, #{e.httpStatus}, #{e.upstreamHttpStatus},
             #{e.latencyMs}, #{e.upstreamLatencyMs}, #{e.requestBytes}, #{e.responseBytes},
             #{e.errorMessage}, #{e.createdAt})
            </foreach>
            </script>
            """)
    int insertBatch(@Param("list") List<GatewayAccessLog> logs);
}
