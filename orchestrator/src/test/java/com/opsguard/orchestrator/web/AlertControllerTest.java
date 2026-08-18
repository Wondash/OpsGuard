package com.opsguard.orchestrator.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.opsguard.core.model.*;
import com.opsguard.orchestrator.security.JwtUtil;
import com.opsguard.orchestrator.service.IncidentService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * AlertController 集成测试（WebMvcTest）：
 * 仅加载 Web 层 + mock IncidentService，不依赖真实 MySQL/Nacos。
 */
@WebMvcTest(AlertController.class)
// 禁用 Security/MockMvc 过滤器，仅测 controller 逻辑本身（不涉及 JWT 鉴权）
@AutoConfigureMockMvc(addFilters = false)
class AlertControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private IncidentService incidentService;

    @MockBean
    private JwtUtil jwtUtil;   // Security/JWT 过滤器依赖，web 切片测试中 mock 掉

    @Test
    void POST告警应触发并返回闭环工单() throws Exception {
        IncidentRecord record = IncidentRecord.received(
                        AlertEvent.of("cpu_usage", "user-service", "CPU over 90%", "cpu", 95, 90))
                .withClassification(new AlertClassification(AlertType.RESOURCE_EXHAUSTION,
                        AlertSeverity.P2, "资源耗尽"));

        when(incidentService.handle(any())).thenReturn(record);

        AlertEvent event = AlertEvent.of("cpu_usage", "user-service", "CPU over 90%", "cpu", 95, 90);

        mockMvc.perform(post("/api/alerts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(event)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLASSIFIED"))
                .andExpect(jsonPath("$.event.serviceName").value("user-service"));
    }

    @Test
    void GET全部工单应返回列表() throws Exception {
        when(incidentService.listAll()).thenReturn(List.of(
                IncidentRecord.received(AlertEvent.of("cpu_usage", "s1", "cpu", "cpu", 90, 80))));

        mockMvc.perform(get("/api/alerts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].event.serviceName").value("s1"));
    }

    @Test
    void GET单个工单存在时返回() throws Exception {
        String id = UUID.randomUUID().toString();
        IncidentRecord record = IncidentRecord.received(
                AlertEvent.of("mem_usage", "s2", "mem", "mem", 90, 80));
        when(incidentService.get(id)).thenReturn(java.util.Optional.of(record));

        mockMvc.perform(get("/api/alerts/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.event.monitorId").value("mem_usage"));
    }

    @Test
    void GET单个工单不存在时返回400() throws Exception {
        when(incidentService.get("not-exist")).thenReturn(java.util.Optional.empty());
        mockMvc.perform(get("/api/alerts/not-exist"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("工单不存在: not-exist"));
    }
}
