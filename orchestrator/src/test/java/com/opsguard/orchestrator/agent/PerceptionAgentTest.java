package com.opsguard.orchestrator.agent;

import com.opsguard.core.exception.OpsGuardException;
import com.opsguard.core.model.AlertClassification;
import com.opsguard.core.model.AlertEvent;
import com.opsguard.core.model.AlertSeverity;
import com.opsguard.core.model.AlertType;
import com.opsguard.orchestrator.llm.LlmService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * PerceptionAgent 单元测试：验证"规则引擎兜底"与"LLM 双实现"两条路径。
 */
class PerceptionAgentTest {

    private LlmService llmService;
    private PerceptionAgent agent;

    @BeforeEach
    void setUp() {
        // 默认 LLM 未启用：isEnabled() 返回 false，走规则引擎
        llmService = mock(LlmService.class);
        when(llmService.isEnabled()).thenReturn(false);
        agent = new PerceptionAgent(llmService);
    }

    /** 构造测试用告警 */
    private AlertEvent alert(String monitorId, String service, String msg,
                             String metric, double val, double thr) {
        return AlertEvent.of(monitorId, service, msg, metric, val, thr);
    }

    @Test
    void 资源类告警应归类为资源耗尽() {
        // CPU 超阈 -> RESOURCE_EXHAUSTION
        AlertClassification c = agent.classify(alert("cpu_usage", "user-service",
                "CPU over 90%", "cpu", 95, 90));
        assertEquals(AlertType.RESOURCE_EXHAUSTION, c.type());
        assertNotNull(c.reason());
    }

    @Test
    void 中间件告警应归类为中间件故障() {
        // mysql 连接池 -> MIDDLEWARE_FAULT（规则优先级：中间件优先于资源）
        AlertClassification c = agent.classify(alert("mysql_pool", "mysql-master",
                "MySQL connection pool exhausted", "connection", 180, 120));
        assertEquals(AlertType.MIDDLEWARE_FAULT, c.type());
    }

    @Test
    void 服务不可用应归类并触发审批门槛() {
        AlertClassification c = agent.classify(alert("port_8080_health", "user-service",
                "port 8080 unreachable", "health", 0, 1));
        assertEquals(AlertType.SERVICE_UNAVAILABLE, c.type());
    }

    @Test
    void 超阈三倍应定级紧急P0() {
        // metricValue 远超 threshold 3 倍 -> P0
        AlertClassification c = agent.classify(alert("mem_usage", "order-service",
                "memory usage", "mem", 300, 80));
        assertEquals(AlertSeverity.P0, c.severity());
    }

    @Test
    void 无法识别类型应抛异常触发升级人工() {
        assertThrows(OpsGuardException.class, () ->
                agent.classify(alert("weird_metric", "strange-svc",
                        "something unknown", "x", 1, 1)));
    }

    @Test
    void LLM启用时优先走LLM推理() {
        // 开启 LLM：isEnabled()=true，classify() 返回 LLM 结果 -> 直接用，不再走规则
        when(llmService.isEnabled()).thenReturn(true);
        AlertClassification llmResult = new AlertClassification(AlertType.NETWORK_ANOMALY,
                AlertSeverity.P1, "LLM 判定网络异常");
        when(llmService.classify(any())).thenReturn(llmResult);

        AlertClassification result = agent.classify(alert("packet_loss", "router-01",
                "packet loss high", "loss", 8, 5));
        assertEquals(AlertType.NETWORK_ANOMALY, result.type());
        assertEquals(AlertSeverity.P1, result.severity());
        // 验证走了 LLM 而非规则
        verify(llmService).classify(any(AlertEvent.class));
    }
}
