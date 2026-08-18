package com.opsguard.orchestrator.service;

import com.opsguard.core.exception.OpsGuardException;
import com.opsguard.core.model.AlertClassification;
import com.opsguard.core.model.AlertEvent;
import com.opsguard.core.model.DisposalAdvice;
import com.opsguard.core.model.IncidentRecord;
import com.opsguard.core.model.IncidentStatus;
import com.opsguard.orchestrator.agent.DisposalAgent;
import com.opsguard.orchestrator.agent.PerceptionAgent;
import com.opsguard.orchestrator.agent.ReportAgent;
import com.opsguard.orchestrator.notify.AlertNotifier;
import com.opsguard.orchestrator.repository.IncidentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

/**
 * 告警编排闭环服务（对应架构中的 Orchestrator 核心）。
 * <p>负责将一条 {@link AlertEvent} 驱动完成整条链路，并<b>持久化到 MySQL</b>：
 * <pre>
 *   接收 -> 感知分类 -> 处置建议 -> 审批门判断 -> 报告生成/升级人工
 * </pre>
 * 工单通过 {@link IncidentRepository} 落库（重启后仍在），替代 demo 版的内存 Map。
 */
@Service
public class IncidentService {

    private static final Logger log = LoggerFactory.getLogger(IncidentService.class);

    private final PerceptionAgent perceptionAgent;
    private final DisposalAgent disposalAgent;
    private final ReportAgent reportAgent;
    private final IncidentRepository repository;
    private final AlertNotifier notifier;

    public IncidentService(PerceptionAgent perceptionAgent,
                           DisposalAgent disposalAgent,
                           ReportAgent reportAgent,
                           IncidentRepository repository,
                           AlertNotifier notifier) {
        this.perceptionAgent = perceptionAgent;
        this.disposalAgent = disposalAgent;
        this.reportAgent = reportAgent;
        this.repository = repository;
        this.notifier = notifier;
    }

    /**
     * 处理一条件告警：完成感知->处置->审批门->报告 全流程，全程落库。
     *
     * @param event 原始告警
     * @return 处理完成后的闭环记录
     */
    public IncidentRecord handle(AlertEvent event) {
        log.info("[编排器] 收到告警: 服务[{}] 指标[{}]=[{}]", event.serviceName(), event.metricName(), event.metricValue());

        // 1. 注册工单（RECEIVED）并持久化
        IncidentRecord received = IncidentRecord.received(event);
        repository.save(received);

        // 2. 感知分类
        AlertClassification classification;
        IncidentRecord escalated = null;
        try {
            classification = perceptionAgent.classify(event);
        } catch (OpsGuardException ex) {
            // 感知 Agent 无法判定 -> 兜底升级人工
            log.warn("[编排器] 感知无法判定，升级人工: {}", ex.getMessage());
            escalated = received.withStatus(IncidentStatus.MANUAL_ESCALATION)
                    .withAdvice(DisposalAdvice.risky(ex.getMessage() + "，请人工介入", List.of()));
            repository.save(escalated);
            notifier.broadcast(escalated);   // 升级人工也推送给大屏
            return escalated;
        }
        IncidentRecord classified = received.withClassification(classification);
        repository.save(classified);

        // 3. 处置建议
        DisposalAdvice advice = disposalAgent.advise(classification);
        IncidentRecord withAdvice = classified.withAdvice(advice);

        // 4. 审批门判断：高危操作需人工审批（demo 模拟通过；真实应等待人工确认）
        if (advice.needsApproval()) {
            log.info("[审批门] 高危处置需人工审批，模拟审批通过：{}", advice.suggestionText());
            withAdvice = withAdvice.withStatus(IncidentStatus.APPROVED);
        }
        repository.save(withAdvice);

        // 5. 报告生成并关闭
        String report = reportAgent.generate(withAdvice);
        IncidentRecord closed = withAdvice.withReport(report);
        repository.save(closed);
        notifier.broadcast(closed);   // 推送到前端实时告警大屏（SSE）

        log.info("[编排器] 工单[{}] 闭环完成，状态={}", closed.id(), closed.status().getDesc());
        return closed;
    }

    /** 按工单 id 查询（数据库） */
    public Optional<IncidentRecord> get(String id) {
        return repository.findById(id);
    }

    /** 查询全部工单（数据库） */
    public List<IncidentRecord> listAll() {
        return repository.findAll();
    }
}
