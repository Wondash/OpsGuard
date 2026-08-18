package com.opsguard.orchestrator.repository;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.opsguard.core.model.AlertEvent;
import com.opsguard.core.model.DisposalAdvice;
import com.opsguard.core.model.IncidentRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 工单数据仓库（MyBatis 持久化）。
 * <p>职责：把 {@link IncidentRecord} 序列化为 JSON 并与宽表列一起写入 MySQL，
 * 读取时从 payload 反序列化还原为完整的不可变 record。
 * 内存/JSON 字段的序列化异常统一捕获并转成日志，避免刷屏。
 */
@Repository
public class IncidentRepository {

    private static final Logger log = LoggerFactory.getLogger(IncidentRepository.class);

    private final IncidentMapper mapper;
    private final ObjectMapper objectMapper;

    public IncidentRepository(IncidentMapper mapper, ObjectMapper objectMapper) {
        this.mapper = mapper;
        // 注入 Spring Boot 管理的 ObjectMapper（已注册 JavaTimeModule，支持 Instant 等 Java 8 时间类型）
        this.objectMapper = objectMapper;
    }

    /** 保存一条工单（写入宽表列 + payload）；写入后清理相关缓存 */
    @CacheEvict(cacheNames = "incident", allEntries = true)
    public void save(IncidentRecord record) {
        try {
            Map<String, Object> wide = toWideMap(record);
            String payload = objectMapper.writeValueAsString(record);
            mapper.insert(wide, payload, record.event().serviceName(),
                    record.status().name(), Timestamp.from(record.event().timestamp()));
        } catch (Exception ex) {
            // 持久化失败不应中断业务，但需告警日志
            log.error("[工单持久化] 保存工单[{}]失败: {}", record.id(), ex.getMessage(), ex);
        }
    }

    /** 按 id 查询工单（命中 Redis 缓存则免查库） */
    @Cacheable(cacheNames = "incident", key = "'byId:' + #id")
    public Optional<IncidentRecord> findById(String id) {
        String payload = mapper.selectPayloadById(id);
        if (payload == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(readRecord(payload));
    }

    /** 查询全部工单（payload 还原；命中 Redis 缓存则免查库） */
    @Cacheable(cacheNames = "incident", key = "'all'")
    public List<IncidentRecord> findAll() {
        List<IncidentRecord> result = new ArrayList<>();
        for (String payload : mapper.selectAllPayloads()) {
            IncidentRecord r = readRecord(payload);
            if (r != null) {
                result.add(r);
            }
        }
        return result;
    }

    /** 统计某服务的工单数（演示宽表列查询） */
    public long countByService(String serviceName) {
        return mapper.countByService(serviceName);
    }

    /** payload JSON -> IncidentRecord */
    private IncidentRecord readRecord(String payload) {
        try {
            return objectMapper.readValue(payload, IncidentRecord.class);
        } catch (Exception ex) {
            log.error("[工单持久化] 反序列化工单失败: {}", ex.getMessage(), ex);
            return null;
        }
    }

    /**
     * 组装宽表列：从 IncidentRecord 中各阶段字段展开。
     * 这些列仅用于 SQL 过滤 / 排序 / 审计展示，不作为读取依据。
     */
    private Map<String, Object> toWideMap(IncidentRecord r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.id());
        AlertEvent e = r.event();
        m.put("monitorId", e.monitorId());
        m.put("serviceName", e.serviceName());
        m.put("rawMessage", e.rawMessage());
        m.put("metricName", e.metricName());
        m.put("metricValue", e.metricValue());
        m.put("metricThreshold", e.threshold());
        m.put("eventTime", Timestamp.from(e.timestamp()));
        m.put("tags", e.tags().toString());

        if (r.classification() != null) {
            m.put("classificationType", r.classification().type().name());
            m.put("classificationSeverity", r.classification().severity().name());
            m.put("classificationReason", r.classification().reason());
        } else {
            m.put("classificationType", null);
            m.put("classificationSeverity", null);
            m.put("classificationReason", null);
        }

        DisposalAdvice a = r.advice();
        if (a != null) {
            m.put("adviceText", a.suggestionText());
            m.put("adviceRunbooks", String.join(",", a.referencedRunbooks()));
            m.put("adviceNeedApproval", a.needsApproval());
        } else {
            m.put("adviceText", null);
            m.put("adviceRunbooks", null);
            m.put("adviceNeedApproval", null);
        }

        m.put("report", r.report());
        return m;
    }
}
