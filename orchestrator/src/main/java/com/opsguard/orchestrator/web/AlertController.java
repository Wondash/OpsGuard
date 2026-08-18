package com.opsguard.orchestrator.web;

import com.opsguard.core.model.AlertEvent;
import com.opsguard.core.model.IncidentRecord;
import com.opsguard.orchestrator.service.IncidentService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 告警研判 REST 接口（供告警模拟器 / 前端 / 调试调用）。
 * <ul>
 *   <li>POST /api/alerts           提交一条原始告警，触发完整研判闭环，返回工单</li>
 *   <li>GET  /api/alerts           列出全部工单</li>
 *   <li>GET  /api/alerts/{id}      查询单个工单</li>
 *   <li>GET  /api/actuator/health  健康探活（Spring Boot 自带）</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/alerts")
public class AlertController {

    private static final Logger log = LoggerFactory.getLogger(AlertController.class);

    private final IncidentService incidentService;

    public AlertController(IncidentService incidentService) {
        this.incidentService = incidentService;
    }

    /** 提交一条原始告警，触发闭环，返回处理后的完整工单 */
    @PostMapping
    public ResponseEntity<IncidentRecord> postAlert(@RequestBody AlertEvent event) {
        log.info("[REST] 收到告警提交: {}", event.serviceName());
        IncidentRecord result = incidentService.handle(event);
        return ResponseEntity.ok(result);
    }

    /** 列出全部工单 */
    @GetMapping
    public List<IncidentRecord> list() {
        return incidentService.listAll();
    }

    /** 按 id 查询单个工单 */
    @GetMapping("/{id}")
    public ResponseEntity<IncidentRecord> get(@PathVariable String id) {
        return incidentService.get(id)
                .map(ResponseEntity::ok)
                .orElseThrow(() -> new com.opsguard.core.exception.OpsGuardException("工单不存在: " + id));
    }

    /** 全局异常处理：把业务异常转成友好 JSON */
    @RestControllerAdvice
    static class GlobalExceptionHandler {
        @ExceptionHandler(com.opsguard.core.exception.OpsGuardException.class)
        public ResponseEntity<Map<String, String>> handleBiz(Exception ex) {
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        }
    }
}
