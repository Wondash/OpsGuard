package com.opsguard.orchestrator.agent;

import com.opsguard.core.model.AlertClassification;
import com.opsguard.core.model.AlertEvent;
import com.opsguard.core.model.AlertSeverity;
import com.opsguard.core.model.AlertType;
import com.opsguard.orchestrator.llm.LlmService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Locale;

/**
 * 感知 Agent：对原始告警做"分类 + 定级"。
 * <p>
 * <b>设计说明</b>：生产环境这里应接入 LLM —— 用 Spring AI 的
 * {@code ChatModel + @Tool/FunctionCalling} 让模型根据告警文本判断类型与级别。
 * demo 为了一键可跑（无 LLM key / 无网络），改用<b>规则引擎</b>实现：
 * 通过监控项名（monitorId / metricName）与原始文本关键字匹配分类，
 * 依据"超阈倍数 / 是否核心指标"定级。规则覆盖不到的类型会抛异常，交由
 * orchestrator 兜底升级人工。
 */
@Component
public class PerceptionAgent {

    private static final Logger log = LoggerFactory.getLogger(PerceptionAgent.class);

    /** LLM 服务（DeepSeek）；默认未启用则走规则引擎兜底 */
    private final LlmService llmService;

    public PerceptionAgent(LlmService llmService) {
        this.llmService = llmService;
    }

    /**
     * 入口：对一条告警事件产出分类结果。
     * <p>双实现：若 {@code app.agent.llm-enabled=true} 且 ChatModel 可用，优先用
     * DeepSeek 推理分类；否则使用规则引擎兜底。规则/LLM 都无法判定时抛
     * {@code OpsGuardException}，由编排层升级人工。
     */
    public AlertClassification classify(AlertEvent event) {
        log.info("[感知Agent] 开始分类: monitorId={}, metric={}={}, threshold={}",
                event.monitorId(), event.metricName(), event.metricValue(), event.threshold());

        // ① LLM 推理（启用时）
        if (llmService.isEnabled()) {
            AlertClassification llmResult = llmService.classify(event);
            if (llmResult != null) {
                log.info("[感知Agent] LLM 分类完成: {} -> {},{}  {}", event.serviceName(),
                        llmResult.type(), llmResult.severity(), llmResult.reason());
                return llmResult;
            }
            log.warn("[感知Agent] LLM 未返回有效分类，回退规则引擎");
        }

        // ② 规则引擎兜底
        AlertType type = inferType(event);
        AlertSeverity severity = inferSeverity(type, event);
        String reason = String.format(
                "命中监控项[%s]，指标[%s]=%.2f 超阈值[%.2f]，判定为[%s %s]",
                event.monitorId(), event.metricName(), event.metricValue(),
                event.threshold(), type.getDesc(), severity.getDesc());

        log.info("[感知Agent] 规则引擎分类完成: {} -> {}", event.serviceName(), reason);
        return new AlertClassification(type, severity, reason);
    }

    /**
     * 第一步：根据监控项名 / 指标名 / 文本推断告警类型。
     * 使用一套"关键字→类型"的规则表，全部命中不到则抛异常（触发人工升级）。
     */
    private AlertType inferType(AlertEvent event) {
        String hay = (event.monitorId() + " " + event.metricName() + " " + event.rawMessage())
                .toLowerCase(Locale.ROOT);

        // 中间件专名是强信号，优先判定（mysql/redis/kafka 等故障多为中间件问题而非单纯资源）
        if (containsAny(hay, "mysql", "redis", "kafka", "mq", "db", "elastic", "zookeeper", "nacos", "rabbit", "oracle", "postgres")) {
            return AlertType.MIDDLEWARE_FAULT;
        }
        if (containsAny(hay, "cpu", "mem", "memory", "disk", "fd", "thread", "connection", "heap", "pool")) {
            return AlertType.RESOURCE_EXHAUSTION;
        }
        if (containsAny(hay, "down", "unreachable", "health", "timeout", "503", "500", "dead")) {
            return AlertType.SERVICE_UNAVAILABLE;
        }
        if (containsAny(hay, "loss", "latency", "packet", "network", "connect")) {
            return AlertType.NETWORK_ANOMALY;
        }
        if (containsAny(hay, "auth", "login", "attack", "scan", "password", "access")) {
            return AlertType.SECURITY_EVENT;
        }
        if (containsAny(hay, "delay", "lag", "inconsist", "sync", "replica")) {
            return AlertType.DATA_ANOMALY;
        }

        // 规则未覆盖 -> 抛异常，由编排层升级人工
        throw new com.opsguard.core.exception.OpsGuardException(
                "无法从告警[" + event.rawMessage() + "]识别告警类型，升级人工研判");
    }

    /**
     * 第二步：定级。
     * 规则：超阈倍数 >= 3 或命中"核心风险关键字"（死/回滚/数据丢失）视为 P0；
     * 超阈 1.5~3 倍或影响面较大为 P1；其余为 P2。
     */
    private AlertSeverity inferSeverity(AlertType type, AlertEvent event) {
        String hay = (event.monitorId() + " " + event.rawMessage()).toLowerCase(Locale.ROOT);
        boolean coreRisk = containsAny(hay, "death", "rollback", "data loss", "cluster");

        if (event.threshold() > 0 && event.metricValue() >= event.threshold() * 3) {
            return AlertSeverity.P0;
        }
        if (coreRisk || (event.threshold() > 0 && event.metricValue() >= event.threshold() * 1.5)) {
            return AlertSeverity.P1;
        }
        return AlertSeverity.P2;
    }

    private boolean containsAny(String text, String... keys) {
        for (String k : keys) {
            if (text.contains(k)) {
                return true;
            }
        }
        return false;
    }
}
