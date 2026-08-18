package com.opsguard.knowledge.repository;

import com.opsguard.knowledge.model.ServiceAsset;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 服务台账(service_asset) 表 Mapper。
 * <p>服务资产信息持久化在 MySQL，用于研判 Agent 判断告警归属与影响面。
 */
@Mapper
public interface ServiceAssetMapper {

    /** 按服务名查台账 */
    @Select("SELECT service_name AS serviceName, service_type AS serviceType, owner, " +
            "upstream_deps AS upstreamDeps, business_line AS businessLine " +
            "FROM service_asset WHERE service_name = #{serviceName}")
    ServiceAsset findByName(@Param("serviceName") String serviceName);

    /** 查询全部台账 */
    @Select("SELECT service_name AS serviceName, service_type AS serviceType, owner, " +
            "upstream_deps AS upstreamDeps, business_line AS businessLine " +
            "FROM service_asset ORDER BY service_name")
    List<ServiceAsset> findAll();
}
