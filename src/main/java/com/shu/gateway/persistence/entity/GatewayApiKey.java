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
@TableName("gateway_api_key")
public class GatewayApiKey {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String keyHash;
    private String keyPrefix;
    private String name;
    private Boolean enabled;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime expiresAt;

    private Integer rateLimitQps;
    private Integer rateLimitBurst;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
