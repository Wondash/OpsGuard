package com.opsguard.alert.simulator;

import com.opsguard.core.model.AlertEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 告警模拟器 REST 调试接口。
 * <ul>
 *   <li>GET  /api/simulate            返回下一条待推送样例的预览</li>
 *   <li>POST /api/simulate/push       手动立即向 Kafka 发一条告警（返回 event 与发送状态）</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/simulate")
public class SimulatorController {

    private static final Logger log = LoggerFactory.getLogger(SimulatorController.class);
    private final AlertGenerator generator;
    private final KafkaTemplate<String, AlertEvent> kafkaTemplate;

    public SimulatorController(AlertGenerator generator, KafkaTemplate<String, AlertEvent> kafkaTemplate) {
        this.generator = generator;
        this.kafkaTemplate = kafkaTemplate;
    }

    /** 返回下一条将被推送的样例（预览） */
    @GetMapping
    public AlertEvent next() {
        return generator.next();
    }

    /**
     * 手动立即推送一条告警到 Kafka topic {@code opsguard-alert}。
     */
    @PostMapping("/push")
    public Map<String, Object> push() {
        AlertEvent event = generator.next();
        log.info("[模拟器] 手动推送: {}", event.serviceName());

        kafkaTemplate.send(AlertPublisher.TOPIC, event.serviceName(), event);
        return Map.of("pushedEventService", event.serviceName(),
                "pushedEventMetric", event.metricName(),
                "topic", AlertPublisher.TOPIC);
    }
}
