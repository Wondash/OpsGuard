package com.opsguard.core.model;

import java.util.UUID;

/**
 * 告警研判闭环记录（聚合根）。
 * <p>一条告警从 {@link AlertEvent} 进入，经过分类 {@link AlertClassification}，
 * 到处置建议 {@link DisposalAdvice}，最终生成报告，全过程汇聚到该对象。
 * 它代表"一次故障从发现到闭环的完整档案"，便于展示与审计。
 *
 * @param id 唯一工单号（UUID）
 * @param event 原始告警事件
 * @param classification 感知分类结果
 * @param advice 处置建议
 * @param report 复盘报告文本（报告 Agent 产出）
 * @param status 生命周期状态
 */
public record IncidentRecord(
        String id,
        AlertEvent event,
        AlertClassification classification,
        DisposalAdvice advice,
        String report,
        IncidentStatus status) {

    /** 新建一条进入平台、尚待分类的记录 */
    public static IncidentRecord received(AlertEvent event) {
        return new IncidentRecord(UUID.randomUUID().toString(), event,
                null, null, null, IncidentStatus.RECEIVED);
    }

    /** 复制并更新分类结果（不变式：返回新对象，原对象不可变） */
    public IncidentRecord withClassification(AlertClassification classification) {
        return new IncidentRecord(id, event, classification, advice, report,
                classification == null ? status : IncidentStatus.CLASSIFIED);
    }

    /** 复制并更新处置建议：仅当处于接收/已分类等早期态时推进为"待处置"，否则保留当前状态（如人工升级） */
    public IncidentRecord withAdvice(DisposalAdvice advice) {
        IncidentStatus next = (status == IncidentStatus.RECEIVED
                || status == IncidentStatus.CLASSIFIED
                || status == IncidentStatus.DISPOSAL_PENDING)
                ? IncidentStatus.DISPOSAL_PENDING
                : status;
        return new IncidentRecord(id, event, classification, advice, report, next);
    }

    /** 复制并更新状态 */
    public IncidentRecord withStatus(IncidentStatus newStatus) {
        return new IncidentRecord(id, event, classification, advice, report, newStatus);
    }

    /** 复制并写入复盘报告，同时进入关闭态 */
    public IncidentRecord withReport(String generatedReport) {
        return new IncidentRecord(id, event, classification, advice, generatedReport, IncidentStatus.CLOSED);
    }
}
