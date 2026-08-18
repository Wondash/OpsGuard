package com.opsguard.orchestrator.llm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.opsguard.core.exception.OpsGuardException;
import com.opsguard.core.model.AlertClassification;
import com.opsguard.core.model.AlertEvent;
import com.opsguard.core.model.AlertSeverity;
import com.opsguard.core.model.AlertType;
import com.opsguard.core.model.DisposalAdvice;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * DeepSeek LLM 服务（OpenAI 兼容端点，v4 Flash）。
 * <p>
 * <b>双实现设计</b>：由配置 {@code app.agent.llm-enabled} 决定
 * <ul>
 *   <li>{@code false}（默认）：不接入 LLM，返回 {@code null}，由 Agent 走规则引擎兜底；</li>
 *   <li>{@code true}：调用 DeepSeek 做真正的感知分类 / 处置建议，返回结构化结果。</li>
 * </ul>
 * 启用前提：{@code spring.ai.openai.enabled=true} 且配置了 DEEPSEEK_API_KEY。
 * 任何 LLM 调用异常 / 解析失败都会抛 {@link OpsGuardException}，由编排层兜底升级人工。
 */
@Service
public class LlmService {

    private static final Logger log = LoggerFactory.getLogger(LlmService.class);

    /** 注入 ChatModel（可选）：LLM 未启用时不存在该 Bean，ObjectProvider 拿到的是 null */
    private final ObjectProvider<ChatModel> chatModelProvider;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${app.agent.llm-enabled:false}")
    private boolean llmEnabled;

    public LlmService(ObjectProvider<ChatModel> chatModelProvider) {
        this.chatModelProvider = chatModelProvider;
    }

    /**
     * LLM 感知分类。返回 null 表示"未启用 LLM"，调用方应使用规则引擎兜底。
     *
     * @param event 原始告警
     * @return 分类结果；若 LLM 未启用返回 null
     */
    public AlertClassification classify(AlertEvent event) {
        if (!llmEnabled) {
            log.info("[LLM] 未启用(app.agent.llm-enabled=false)，感知走规则引擎兜底");
            return null;
        }
        if (!isModelAvailable()) {
            throw new OpsGuardException("LLM 已启用但 ChatModel 未初始化（请设置 DEEPSEEK_API_KEY 并开启 spring.ai.openai.enabled）");
        }

        String prompt = """
                你是一名 AIOps 告警研判专家。根据给出的监控告警，判断告警类型与紧急级别。
                告警类型只能是以下枚举之一：RESOURCE_EXHAUSTION, SERVICE_UNAVAILABLE,
                MIDDLEWARE_FAULT, NETWORK_ANOMALY, SECURITY_EVENT, DATA_ANOMALY。
                紧急级别只能是：P0(紧急/核心链路), P1(严重), P2(一般)。
                只输出 JSON，不要额外文字。格式：
                {"type":"<枚举>","severity":"<P0|P1|P2>","reason":"简短判定依据"}
                告警：monitorId=%s, metricName=%s, value=%.2f, threshold=%.2f, rawMessage=%s
                """.formatted(event.monitorId(), event.metricName(), event.metricValue(),
                event.threshold(), event.rawMessage());

        String text = call(prompt);
        try {
            JsonNode node = objectMapper.readTree(text);
            AlertType type = AlertType.valueOf(node.get("type").asText().trim());
            AlertSeverity severity = AlertSeverity.valueOf(node.get("severity").asText().trim());
            String reason = node.has("reason") ? node.get("reason").asText() : "LLM 判定";
            log.info("[LLM分类] {} {} -> {},{}: {}", event.serviceName(),
                    event.metricName(), type, severity, reason);
            return new AlertClassification(type, severity, reason);
        } catch (Exception ex) {
            log.warn("[LLM分类] LLM 输出解析失败，转人工: {}", text);
            throw new OpsGuardException("LLM 感知输出无法解析，请人工研判", ex);
        }
    }

    /**
     * 基于分类结果生成处置建议。返回 null 表示 LLM 未启用。
     */
    public DisposalAdvice advise(AlertClassification classification) {
        if (!llmEnabled) {
            return null;
        }
        if (!isModelAvailable()) {
            throw new OpsGuardException("LLM 已启用但 ChatModel 未初始化");
        }
        String prompt = """
                基于下述告警分类，给出处置建议。高危操作（重启/回滚/切流/隔离/暂停上游）需
                "needsApproval":true，否则 false。
                只输出 JSON：{"suggestion":"处置建议文字","needsApproval":true/false,"runbooks":["可选手册id"]}
                分类：type=%s, severity=%s, reason=%s
                """.formatted(classification.type(), classification.severity(),
                classification.reason());

        String text = call(prompt);
        try {
            JsonNode node = objectMapper.readTree(text);
            String suggestion = node.get("suggestion").asText();
            boolean needsApproval = node.has("needsApproval") && node.get("needsApproval").asBoolean();
            java.util.List<String> runbooks = new java.util.ArrayList<>();
            if (node.has("runbooks") && node.get("runbooks").isArray()) {
                node.get("runbooks").forEach(r -> runbooks.add(r.asText()));
            }
            return new DisposalAdvice(suggestion, runbooks, needsApproval);
        } catch (Exception ex) {
            log.warn("[LLM处置] 输出解析失败，转人工: {}", text);
            throw new OpsGuardException("LLM 处置输出无法解析，请人工研判", ex);
        }
    }

    /** 是否可用：已启用 LLM 且存在 ChatModel Bean */
    public boolean isEnabled() {
        return llmEnabled && isModelAvailable();
    }

    private boolean isModelAvailable() {
        return chatModelProvider.getIfAvailable() != null;
    }

    /** 调用一次 ChatModel，返回纯文本 */
    private String call(String prompt) {
        ChatModel model = chatModelProvider.getIfAvailable();
        if (model == null) {
            throw new OpsGuardException("ChatModel Bean 不存在，无法调用 LLM");
        }
        try {
            var response = model.call(new Prompt(new UserMessage(prompt)));
            return response.getResult().getOutput().getText();
        } catch (Exception ex) {
            log.error("[LLM] 调用 DeepSeek 异常: {}", ex.getMessage(), ex);
            throw new OpsGuardException("调用 DeepSeek 失败: " + ex.getMessage(), ex);
        }
    }
}
