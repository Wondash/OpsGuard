package com.opsguard.orchestrator.kafka;

import com.opsguard.core.model.AlertEvent;
import com.opsguard.orchestrator.service.IncidentService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * 告警事件流消费者。
 * <p>监听 Kafka topic {@code opsguard-alert}，收到模拟监控平台推送的告警，转交
 * {@link IncidentService} 驱动研判闭环。生产环境由告警源（Prometheus 等）经
 * 事件通道推入本 topic。
 */
@Component
public class AlertKafkaConsumer {

    private static final Logger log = LoggerFactory.getLogger(AlertKafkaConsumer.class);

    private final IncidentService incidentService;

    public AlertKafkaConsumer(IncidentService incidentService) {
        this.incidentService = incidentService;
    }

    /**
     * 消费一条告警事件（topic: opsguard-alert，groupId: opsguard-orchestrator）。
     * JsonDeserializer 会自动反序列化为 {@link AlertEvent}。
     */
    @KafkaListener(topics = "opsguard-alert")
    public void onAlert(AlertEvent event) {
        log.info("[Kafka消费] 收到告警: 服务[{}] 指标[{}]=[{}]",
                event.serviceName(), event.metricName(), event.metricValue());
        incidentService.handle(event);
    }
}
