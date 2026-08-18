package com.opsguard.gateway.filter;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * 全局日志过滤器（占位演示）。
 * <p>打印每次经过网关的请求 URI，便于演示观察"前端/模拟器 -> 网关 -> 服务"的转发链路。
 * 生产可在此接入 JWT 鉴权、限流、审计日志。
 */
@Component
public class GatewayLogFilter implements GlobalFilter, Ordered {

    private static final Logger log = LoggerFactory.getLogger(GatewayLogFilter.class);

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String path = exchange.getRequest().getURI().getPath();
        String method = exchange.getRequest().getMethod().name();
        log.info("[网关] -> {} {}", method, path);
        return chain.filter(exchange);
    }

    /** 过滤器执行顺序：越小越先执行；这里放较低优先级，不影响业务过滤链 */
    @Override
    public int getOrder() {
        return -100;
    }
}
