package com.opsguard.alert.simulator;

import com.opsguard.core.model.AlertEvent;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 告警数据生成器：构造各类监控场景的原始告警。
 * <p>模拟 D5000/监控平台的不同告警形态，供演示告警研判闭环。
 * 使用内置样例库轮询产生，便于观察不同分类/定级效果。
 */
@Component
public class AlertGenerator {

    /** 循环计数器，保证轮询产生不同样例 */
    private final AtomicInteger index = new AtomicInteger(0);

    /**
     * 内置样例库：涵盖资源耗尽/服务不可用/中间件故障/网络/安全/数据 六类场景。
     * 每个样例字段与真实监控告警对齐。
     */
    private static final List<AlertEvent> SAMPLES = List.of(
            AlertEvent.of("cpu_usage", "user-service", "CPU utilization over 90% for 5 minutes",
                    "cpu", 95.0, 90.0),
            AlertEvent.of("mem_usage", "order-service", "Memory heap usage exceeded threshold",
                    "mem", 92.4, 80.0),
            AlertEvent.of("disk_usage", "storage-node-03", "Disk usage reached 96%, data at risk",
                    "disk", 96.0, 90.0),
            AlertEvent.of("port_8080_health", "user-service", "HTTP port 8080 unreachable, service down",
                    "health", 0.0, 1.0),
            AlertEvent.of("mysql_pool", "mysql-master", "MySQL connection pool exhausted",
                    "connection", 180.0, 120.0),
            AlertEvent.of("kafka_lag", "kafka-cluster", "Consumer lag exceeds threshold, data delay",
                    "lag", 500.0, 100.0),
            AlertEvent.of("packet_loss", "edge-router-01", "Network packet loss ratio abnormal",
                    "loss", 8.0, 5.0),
            AlertEvent.of("login_failure", "gateway", "Repeated login failures detected, possible attack",
                    "auth", 120.0, 30.0)
    );

    /**
     * 产生下一条模拟告警（轮询样例库）。
     *
     * @return 原始告警事件
     */
    public AlertEvent next() {
        int i = index.getAndIncrement() % SAMPLES.size();
        return SAMPLES.get(i);
    }

    /** 样例总数（供控制台提示） */
    public int size() {
        return SAMPLES.size();
    }

    /** 附加机房标签示例（演示 tags 字段） */
    public static Map<String, String> envTags(String env) {
        return Map.of("env", env, "region", "cn-north-1");
    }
}
