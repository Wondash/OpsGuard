package com.opsguard.orchestrator;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.kafka.annotation.EnableKafka;

/**
 * OpsGuard 编排微服务入口。
 * <p>承载 Orchestrator 编排层：告警路由、任务编排、终态判断、兜底升级人工。
 * demo 关闭了 Nacos 注册（见 application.yml），本地即可直接运行，
 * 便于无 Docker 环境演示。
 */
@EnableCaching        // 启用 Spring Cache（配合 Redis 缓存工单查询）
@EnableKafka          // 启用 Kafka 消费者（@KafkaListener 扫描）
@SpringBootApplication
public class OrchestratorApplication {

    public static void main(String[] args) {
        SpringApplication.run(OrchestratorApplication.class, args);
    }
}
