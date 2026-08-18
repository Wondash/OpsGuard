package com.opsguard.knowledge.model;

/**
 * 服务台账 —— 受监控服务的元信息。
 * <p>描述服务的技术属性（类型、上游依赖、负责人），供研判 Agent 判断影响面、
 * 定位告警归属的服务。
 * <p>说明：upstreamDeps 以逗号分隔字符串存储（如 "user-service,mysql-master"），
 * 与 MySQL 的 service_asset.upstream_deps 列直接映射，避免 record 与 List 的类型转换。
 *
 * @param serviceName 服务名（与告警事件中的 serviceName 对齐）
 * @param serviceType 服务类型（微服务/中间件/基础设施）
 * @param owner 负责人/团队
 * @param upstreamDeps 上游依赖列表（逗号分隔字符串）
 * @param businessLine 业务线
 */
public record ServiceAsset(
        String serviceName,
        String serviceType,
        String owner,
        String upstreamDeps,
        String businessLine) {
}
