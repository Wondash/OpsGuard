package com.opsguard.core.model;

/**
 * 感知 Agent 的分类结果。
 * <p>对一条 {@link AlertEvent} 产出：是什么类型的告警 + 定级到多严重。
 * 生产环境下该结果通常由 LLM + 规则共同给出；demo 中由规则引擎直接得出。
 *
 * @param type 告警类型
 * @param severity 告警定级
 * @param reason 判定依据说明（可读，便于审计与前端展示）
 */
public record AlertClassification(AlertType type, AlertSeverity severity, String reason) {
}
