package com.opsguard.alert.simulator;

import com.opsguard.core.model.AlertEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 告警调度器：定时生成模拟告警并推送到 Kafka 事件流。
 * <p>把模拟监控平台的告警以 {@link AlertEvent} 发到 topic {@code opsguard-alert}，
 * 由 orchestrator 的 {@code AlertKafkaConsumer} 消费并驱动研判闭环。
 * 生产环境由真实监控源（Prometheus 等）接入同一 topic。
 */
@Component
public class AlertPublisher {

    private static final Logger log = LoggerFactory.getLogger(AlertPublisher.class);

    /** 告警事件流 topic（与 orchestrator 消费者一致） */
    public static final String TOPIC = "opsguard-alert";

    private final AlertGenerator generator;
    private final KafkaTemplate<String, AlertEvent> kafkaTemplate;

    @Value("${alert-simulator.push-interval-ms:8000}")
    private long pushIntervalMs;

    public AlertPublisher(AlertGenerator generator, KafkaTemplate<String, AlertEvent> kafkaTemplate) {
        this.generator = generator;
        this.kafkaTemplate = kafkaTemplate;
    }

    /**
     * 每 N 毫秒推送一条模拟告警到 Kafka（生产由监控平台告警源驱动）。
     */
    @Scheduled(fixedDelayString = "${alert-simulator.push-interval-ms:8000}", initialDelay = 3000)
    public void pushOneAlert() {
        AlertEvent event = generator.next();
        log.info("[模拟器] 生成并发送告警到 Kafka[{}]: 服务[{}] 指标[{}]=[{}]",
                TOPIC, event.serviceName(), event.metricName(), event.metricValue());

        try {
            kafkaTemplate.send(TOPIC, event.serviceName(), event);
            log.info("[模拟器] 已发送: {}", event.serviceName());
        } catch (Exception ex) {
            log.warn("[模拟器] Kafka 发送失败（Kafka 未启动？）: {}", ex.getMessage());
        }
    }
}
