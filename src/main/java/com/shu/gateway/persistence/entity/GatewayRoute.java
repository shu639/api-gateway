package com.shu.gateway.persistence.entity;

import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("gateway_route")
public class GatewayRoute {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String name;
    private String pathPattern;
    private String httpMethod;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String stripPrefix;

    private Boolean authRequired;
    private Integer timeoutMs;
    private Integer retryCount;
    private Integer rateLimitQps;
    private Integer rateLimitBurst;
    private Boolean cbEnabled;
    private Integer cbWindowSize;
    private Integer cbMinCalls;
    private Integer cbFailureRate;
    private Integer cbOpenMs;
    private Boolean enabled;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
