package com.shu.gateway.persistence.entity;

import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("gateway_metrics_minute")
public class GatewayMetricsMinute {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long routeId;
    private LocalDateTime minuteStart;
    private Long requestCount;
    private Long errorCount;
    private Double qps;
    private Long avgLatencyMs;
    private Long p50Ms;
    private Long p95Ms;
    private Long p99Ms;
}
