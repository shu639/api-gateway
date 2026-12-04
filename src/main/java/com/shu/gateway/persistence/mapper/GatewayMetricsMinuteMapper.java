package com.shu.gateway.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.shu.gateway.persistence.entity.GatewayMetricsMinute;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface GatewayMetricsMinuteMapper extends BaseMapper<GatewayMetricsMinute> {

    @Insert("""
            INSERT INTO gateway_metrics_minute
            (route_id, minute_start, request_count, error_count, qps,
             avg_latency_ms, p50_ms, p95_ms, p99_ms)
            VALUES
            (#{routeId}, #{minuteStart}, #{requestCount}, #{errorCount}, #{qps},
             #{avgLatencyMs}, #{p50Ms}, #{p95Ms}, #{p99Ms})
            ON DUPLICATE KEY UPDATE
            request_count = VALUES(request_count),
            error_count = VALUES(error_count),
            qps = VALUES(qps),
            avg_latency_ms = VALUES(avg_latency_ms),
            p50_ms = VALUES(p50_ms),
            p95_ms = VALUES(p95_ms),
            p99_ms = VALUES(p99_ms)
            """)
    int upsert(GatewayMetricsMinute metric);
}
