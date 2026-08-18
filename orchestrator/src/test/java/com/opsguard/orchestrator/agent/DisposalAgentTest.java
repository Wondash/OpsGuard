package com.opsguard.orchestrator.agent;

import com.opsguard.core.model.AlertClassification;
import com.opsguard.core.model.AlertSeverity;
import com.opsguard.core.model.AlertType;
import com.opsguard.core.model.DisposalAdvice;
import com.opsguard.orchestrator.llm.LlmService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * DisposalAgent 单元测试：规则引擎兜底 + LLM 双实现。
 */
class DisposalAgentTest {

    private LlmService llmService;
    private DisposalAgent agent;

    @BeforeEach
    void setUp() {
        llmService = mock(LlmService.class);
        when(llmService.isEnabled()).thenReturn(false); // 默认规则引擎
        agent = new DisposalAgent(llmService);
    }

    private AlertClassification cls(AlertType type, AlertSeverity sev) {
        return new AlertClassification(type, sev, "test reason");
    }

    @Test
    void 服务不可用处置需审批() {
        DisposalAdvice a = agent.advise(cls(AlertType.SERVICE_UNAVAILABLE, AlertSeverity.P1));
        assertTrue(a.needsApproval(), "服务不可用通常涉及重启/回滚，需审批门");
        assertFalse(a.referencedRunbooks().isEmpty());
    }

    @Test
    void 低危资源告警简短建议不需审批() {
        DisposalAdvice a = agent.advise(cls(AlertType.RESOURCE_EXHAUSTION, AlertSeverity.P2));
        assertFalse(a.needsApproval());
        assertNotNull(a.suggestionText());
    }

    @Test
    void 安全事件必须审批() {
        DisposalAdvice a = agent.advise(cls(AlertType.SECURITY_EVENT, AlertSeverity.P1));
        assertTrue(a.needsApproval());
    }

    @Test
    void LLM启用时由LLM生成处置建议() {
        when(llmService.isEnabled()).thenReturn(true);
        DisposalAdvice llmAdvice = new DisposalAdvice("LLM 生成的建议：扩容", java.util.List.of(), true);
        when(llmService.advise(any())).thenReturn(llmAdvice);

        DisposalAdvice result = agent.advise(cls(AlertType.MIDDLEWARE_FAULT, AlertSeverity.P0));
        assertEquals("LLM 生成的建议：扩容", result.suggestionText());
        // 验证走 LLM
        verify(llmService).advise(any(AlertClassification.class));
    }
}
