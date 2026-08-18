package com.opsguard.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * OpsGuard API 网关入口（统一入口，前端只访问它）。
 * <p>基于 Spring Cloud Gateway（WebFlux），按 {@code spring.cloud.gateway.routes}
 * 将请求路由到各微服务。demo 关闭 Nacos，路由直接指向本机各服务端口，
 * 便于无 Docker 环境联调；生产可改为 lb:// 服务名 + Nacos 服务发现。
 */
@SpringBootApplication
public class GatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(GatewayApplication.class, args);
    }
}
