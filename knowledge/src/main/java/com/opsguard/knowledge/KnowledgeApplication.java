package com.opsguard.knowledge;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * OpsGuard 知识库/数据层微服务入口。
 * <p>承载知识层：处置手册 + 服务台账 + 历史故障案例，供研判/处置 Agent 检索。
 * demo 用内存实现，关闭 Nacos；生产由 pgvector 向量库 + MySQL 承载。
 */
@SpringBootApplication
public class KnowledgeApplication {

    public static void main(String[] args) {
        SpringApplication.run(KnowledgeApplication.class, args);
    }
}
