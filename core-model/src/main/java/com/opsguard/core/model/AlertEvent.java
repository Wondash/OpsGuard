package com.opsguard.core.model;

import java.time.Instant;
import java.util.Map;

/**
 * 原始告警事件（从 Kafka 消费，或由告警模拟器 / REST 接口产生）。
 * <p>它是告警研判闭环的输入，包含监控平台原始字段。使用 record 保证不可变，
 * 便于并发消费与序列化。
 *
 * @param monitorId   监控项标识（如 cpu_usage / mem_usage / port_3306_health）
 * @param serviceName 所属服务 / 主机名（如 order-service / node-01）
 * @param rawMessage  监控平台原始告警文本（供感知 Agent 解析）
 * @param metricName  指标名（cpu/mem/disk/qps/latency/error_rate/...）
 * @param metricValue 当前指标值
 * @param threshold   触发阈值（超过该值告警）
 * @param timestamp   告警发生时间戳
 * @param tags        可选的附加标签（机房、环境、业务线等）
 */
public record AlertEvent(
        String monitorId,
        String serviceName,
        String rawMessage,
        String metricName,
        double metricValue,
        double threshold,
        Instant timestamp,
        Map<String, String> tags) {

    /**
     * 紧凑构造器：对非空校验 + 缺省兜底。
     * - timestamp 为空时记录为当前时间（入参常省略时间，由平台补齐）
     * - tags 为空时置为空 Map，避免下游 NPE
     */
    public AlertEvent {
        timestamp = timestamp == null ? Instant.now() : timestamp;
        tags = tags == null ? Map.of() : tags;
    }

    /**
     * 便捷工厂：仅需核心字段构造。
     */
    public static AlertEvent of(String monitorId, String serviceName, String rawMessage,
                                String metricName, double metricValue, double threshold) {
        return new AlertEvent(monitorId, serviceName, rawMessage, metricName,
                metricValue, threshold, Instant.now(), Map.of());
    }
}
