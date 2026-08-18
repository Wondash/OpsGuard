package com.opsguard.orchestrator.web;

import com.opsguard.core.model.IncidentRecord;
import com.opsguard.orchestrator.notify.AlertNotifier;
import com.opsguard.orchestrator.service.IncidentService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

/**
 * 告警实时推送（SSE）：
 * <ul>
 *   <li>GET /api/alerts/stream?limit=N  订阅实时告警流（EventSource）；N&gt;0 时先回放最近 N 条</li>
 * </ul>
 * 新工单由 {@link IncidentService} 闭环结束后广播到所有订阅者（见 {@link AlertNotifier}）。
 */
@RestController
@RequestMapping("/api/alerts")
public class AlertStreamController {

    private static final Logger log = LoggerFactory.getLogger(AlertStreamController.class);

    private final IncidentService incidentService;
    private final AlertNotifier notifier;

    public AlertStreamController(IncidentService incidentService, AlertNotifier notifier) {
        this.incidentService = incidentService;
        this.notifier = notifier;
    }

    /**
     * 订阅实时告警流。先按需回放历史，再建立 SSE 长连接等待后续推送。
     */
    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@RequestParam(required = false, defaultValue = "0") int limit) {
        // 回放最近 limit 条历史（若要求）
        if (limit > 0) {
            incidentService.listAll().stream().limit(limit).forEach(r -> {
                SseEmitter tmp = new SseEmitter();
                try {
                    tmp.send(SseEmitter.event().data(r));
                } catch (Exception ignored) {
                }
                tmp.complete();
            });
        }
        return notifier.subscribe();
    }
}
