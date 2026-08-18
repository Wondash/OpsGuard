package com.opsguard.orchestrator.notify;

import com.opsguard.core.model.IncidentRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 告警实时推送广播器。
 * <p>维护当前活跃的 SSE 订阅者，闭环完成后由编排层调用 {@link #broadcast}
 * 把新工单推送所有订阅者。与 {@code AlertStreamController} 解耦（controller 负责建连，
 * 这里负责广播），避免 controller 与 service 的循环依赖。
 */
@Component
public class AlertNotifier {

    private static final Logger log = LoggerFactory.getLogger(AlertNotifier.class);
    private static final long SSE_TIMEOUT = 0L;

    /** 当前活跃 SSE 订阅者 */
    private final List<SseEmitter> emitters = new CopyOnWriteArrayList<>();
    private final AtomicLong sequence = new AtomicLong(0);

    /** 注册一个新订阅者 */
    public SseEmitter subscribe() {
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT);
        emitters.add(emitter);
        log.info("[通知] 新客户端订阅，当前 {} 个连接", emitters.size());

        emitter.onCompletion(() -> emitters.remove(emitter));
        emitter.onTimeout(() -> emitters.remove(emitter));
        emitter.onError(e -> emitters.remove(emitter));
        return emitter;
    }

    /** 广播一条新工单给所有订阅者（若某连接已失效则移除，避免写往关闭连接报错） */
    public void broadcast(IncidentRecord record) {
        boolean removed = false;
        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event()
                        .id(String.valueOf(sequence.incrementAndGet()))
                        .data(record));
            } catch (Exception ex) {
                // 连接可能已被客户端关闭；安全移除，避免后续再写
                emitters.remove(emitter);
                removed = true;
            }
        }
        if (removed && log.isDebugEnabled()) {
            log.debug("[通知] 清理失效 SSE 连接，剩余 {}", emitters.size());
        }
        if (!emitters.isEmpty()) {
            log.debug("[通知] 广播工单 {}, {} 个连接", record.id(), emitters.size());
        }
    }

    /** 活跃连接数（测试/监控用） */
    public int activeCount() {
        return emitters.size();
    }
}
