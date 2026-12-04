package com.shu.gateway.persistence.entity;

import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("gateway_access_log")
public class GatewayAccessLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String traceId;
    private Long routeId;
    private Long apiKeyId;
    private String method;
    private String requestPath;
    private String queryString;
    private String clientIp;
    private Integer httpStatus;
    private Integer upstreamHttpStatus;
    private Long latencyMs;
    private Long upstreamLatencyMs;
    private Integer requestBytes;
    private Integer responseBytes;
    private String errorMessage;
    private LocalDateTime createdAt;
}
