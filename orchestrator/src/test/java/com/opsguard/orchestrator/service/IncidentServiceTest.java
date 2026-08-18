package com.opsguard.orchestrator.service;

import com.opsguard.core.exception.OpsGuardException;
import com.opsguard.core.model.*;
import com.opsguard.orchestrator.agent.DisposalAgent;
import com.opsguard.orchestrator.agent.PerceptionAgent;
import com.opsguard.orchestrator.agent.ReportAgent;
import com.opsguard.orchestrator.notify.AlertNotifier;
import com.opsguard.orchestrator.repository.IncidentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * IncidentService 单元测试：验证完整编排闭环与"升级人工"兜底路径。
 */
class IncidentServiceTest {

    private PerceptionAgent perceptionAgent;
    private DisposalAgent disposalAgent;
    private ReportAgent reportAgent;
    private IncidentRepository repository;
    private AlertNotifier notifier;
    private IncidentService service;

    @BeforeEach
    void setUp() {
        perceptionAgent = mock(PerceptionAgent.class);
        disposalAgent = mock(DisposalAgent.class);
        reportAgent = mock(ReportAgent.class);
        repository = mock(IncidentRepository.class);
        notifier = mock(AlertNotifier.class);
        service = new IncidentService(perceptionAgent, disposalAgent, reportAgent, repository, notifier);
    }

    private AlertEvent alert() {
        return AlertEvent.of("cpu_usage", "user-service", "CPU over 90%", "cpu", 95, 90);
    }

    @Test
    void 告警应完成完整闭环并落库() {
        AlertClassification cls = new AlertClassification(AlertType.RESOURCE_EXHAUSTION,
                AlertSeverity.P2, "resources");
        DisposalAdvice advice = DisposalAdvice.simple("扩容或清理");
        when(perceptionAgent.classify(any())).thenReturn(cls);
        when(disposalAgent.advise(cls)).thenReturn(advice);
        when(reportAgent.generate(any())).thenReturn("复盘报告");

        IncidentRecord result = service.handle(alert());

        // 闭环完成，状态关闭
        assertEquals(IncidentStatus.CLOSED, result.status());
        assertNotNull(result.classification());
        assertNotNull(result.advice());
        assertNotNull(result.report());
        // 落库被调用（整个流程多次保存）
        verify(repository, atLeastOnce()).save(any());
    }

    @Test
    void 高危审批门告警最终仍可闭环() {
        AlertClassification cls = new AlertClassification(AlertType.SERVICE_UNAVAILABLE,
                AlertSeverity.P1, "svc down");
        DisposalAdvice advice = DisposalAdvice.risky("重启服务", java.util.List.of("runbook-restart"));
        when(perceptionAgent.classify(any())).thenReturn(cls);
        when(disposalAgent.advise(cls)).thenReturn(advice);
        when(reportAgent.generate(any())).thenReturn("复盘");

        IncidentRecord result = service.handle(alert());
        assertEquals(IncidentStatus.CLOSED, result.status());
        assertTrue(result.advice().needsApproval());
    }

    @Test
    void 感知无法分类应升级人工() {
        // 感知 Agent 抛 OpsGuardException -> 编排层兜底升级人工
        when(perceptionAgent.classify(any())).thenThrow(
                new OpsGuardException("无法识别类型，请人工研判"));

        IncidentRecord result = service.handle(alert());
        assertEquals(IncidentStatus.MANUAL_ESCALATION, result.status());
        // 升级人工记录已落库
        verify(repository, atLeastOnce()).save(argThat(
                r -> r.status() == IncidentStatus.MANUAL_ESCALATION));
    }

    @Test
    void 按id可查询已落库工单() {
        IncidentRecord record = IncidentRecord.received(alert());
        when(repository.findById("abc")).thenReturn(Optional.of(record));
        assertTrue(service.get("abc").isPresent());
        assertFalse(service.get("nope").isPresent());
    }
}
