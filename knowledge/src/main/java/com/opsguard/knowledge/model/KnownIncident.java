package com.opsguard.knowledge.model;

import java.time.Instant;

/**
 * 历史故障案例 —— 知识库中"已闭环的根因/处置复盘"，供新告警检索相似案例。
 * <p>在完整方案中，这里应在告警闭环后自动回流积累（成功案例回流知识库）。
 *
 * @param id 案例唯一标识
 * @param title 案例标题
 * @param symptom 现象描述（检索时与告警文本匹配）
 * @param rootCause 根因分析
 * @param resolution 处置/修复步骤
 * @param closedAt 关闭时间
 */
public record KnownIncident(
        String id,
        String title,
        String symptom,
        String rootCause,
        String resolution,
        Instant closedAt) {
}
