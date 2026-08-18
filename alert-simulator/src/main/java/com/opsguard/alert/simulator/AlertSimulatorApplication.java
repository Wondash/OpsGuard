package com.opsguard.alert.simulator;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 告警模拟器入口。
 * <p>模拟监控平台（如 Prometheus/自研监控）周期性产生告警。
 * demo 默认把告警打到控制台，并可通过 REST 手动触发；加入 Kafka 后可发布到事件流，
 * 由 orchestrator（或其 Kafka 消费者）接收。
 */
@SpringBootApplication
@EnableScheduling   // 启用 @Scheduled 定时任务
public class AlertSimulatorApplication {

    public static void main(String[] args) {
        SpringApplication.run(AlertSimulatorApplication.class, args);
    }
}
