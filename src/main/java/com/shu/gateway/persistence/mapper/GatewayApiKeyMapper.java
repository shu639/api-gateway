package com.shu.gateway.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.shu.gateway.persistence.entity.GatewayApiKey;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface GatewayApiKeyMapper extends BaseMapper<GatewayApiKey> {
}
