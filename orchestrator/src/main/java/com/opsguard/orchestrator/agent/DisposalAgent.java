package com.opsguard.orchestrator.agent;

import com.opsguard.core.model.AlertClassification;
import com.opsguard.core.model.DisposalAdvice;
import com.opsguard.core.model.AlertSeverity;
import com.opsguard.orchestrator.llm.LlmService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * 处置 Agent：根据感知 {@link AlertClassification} 生成处置建议。
 * <p>
 * 规则化实现，覆盖"谁来处置、怎么处置、是否需人工审批门"。核心规则：
 * <ul>
 *   <li>P0 / P1 高危（重启、回滚、扩容、切流）→ {@code needsApproval=true} 进入人工审批门</li>
 *   <li>常规指标超阈 → 给出扩缩容 / 清理 / 降低探测等低危建议，可不审批</li>
 * </ul>
 * 生产环境可替换为 LLM 结合运行手册（RAG）生成更丰富建议。
 */
@Component
public class DisposalAgent {

    private static final Logger log = LoggerFactory.getLogger(DisposalAgent.class);

    /** LLM 服务（DeepSeek）；默认未启用则走规则引擎兜底 */
    private final LlmService llmService;

    public DisposalAgent(LlmService llmService) {
        this.llmService = llmService;
    }

    /**
     * 依据分类结果给出处置建议。
     * <p>双实现：LLM 启用时由 DeepSeek 生成处置建议（含是否审批门）；否则规则引擎兜底。
     *
     * @param classification 感知分类结果
     * @return 处置建议（含是否需审批门）
     */
    public DisposalAdvice advise(AlertClassification classification) {
        var type = classification.type();
        var severity = classification.severity();
        log.info("[处置Agent] 为 {}({}) 生成处置建议", type.getDesc(), severity.getDesc());

        // ① LLM 推理（启用时）
        if (llmService.isEnabled()) {
            DisposalAdvice llmAdvice = llmService.advise(classification);
            if (llmAdvice != null) {
                log.info("[处置Agent] LLM 处置建议(需审批={}): {}",
                        llmAdvice.needsApproval(), llmAdvice.suggestionText());
                return llmAdvice;
            }
            log.warn("[处置Agent] LLM 未返回有效建议，回退规则引擎");
        }

        switch (type) {
            case RESOURCE_EXHAUSTION -> {
                // 资源耗尽：扩容 / 清理 / 重启，扩容属变更操作判为高危
                String text = severity == AlertSeverity.P0
                        ? "立即扩容或重启实例以释放资源；P0 属核心链路，需值班长审批后进行扩容变更"
                        : "建议清理堆积连接并观察；若持续可横向扩容 1 个实例";
                log.info("[处置Agent] 建议需审批: {}", severity == AlertSeverity.P0);
                return severity == AlertSeverity.P0
                        ? DisposalAdvice.risky(text, java.util.List.of("runbook-resource-hotspot"))
                        : DisposalAdvice.simple(text);
            }
            case SERVICE_UNAVAILABLE -> {
                // 服务不可用：重启 / 回滚发布，always 需审批
                String text = "服务不可用，建议先探活确认进程，随后重启实例；若由最近发布引入应回滚到上一版本（需审批门）";
                log.info("[处置Agent] 建议需审批: true");
                return DisposalAdvice.risky(text, java.util.List.of("runbook-restart", "runbook-rollback"));
            }
            case MIDDLEWARE_FAULT -> {
                String text = severity == AlertSeverity.P0
                        ? "中间件故障影响面大，建议切流至备用集群并联系 DBA/中间件专责（需审批门）"
                        : "检查中间件连接池与慢查询，必要时重启该中间件实例";
                return severity == AlertSeverity.P0
                        ? DisposalAdvice.risky(text, java.util.List.of("runbook-mw-switch"))
                        : DisposalAdvice.simple(text);
            }
            case NETWORK_ANOMALY -> {
                String text = "网络丢包/延迟异常，建议先定位网络段并检查网关连通性，通常无需停机操作";
                return DisposalAdvice.simple(text);
            }
            case SECURITY_EVENT -> {
                // 安全事件一律升级人工
                String text = "检测到安全事件，建议立即隔离相关 IP 并升级安全专责处置（需审批门）";
                return DisposalAdvice.risky(text, java.util.List.of("runbook-security-isolate"));
            }
            case DATA_ANOMALY -> {
                String text = "数据异常（延迟/不一致），建议核对消费位点与同步链路，必要时暂停该链路上游（需审批门）";
                return severity == AlertSeverity.P0
                        ? DisposalAdvice.risky(text, java.util.List.of("runbook-data-check"))
                        : DisposalAdvice.simple(text);
            }
        }
        // 理论上不可达；兜底返回低危建议
        return DisposalAdvice.simple("无法识别类型，升级人工确认");
    }
}
