package com.opsguard.knowledge.model;

import java.time.Instant;

/**
 * 处置手册（Runbook）——知识库中的操作手册条目。
 * <p>描述某类告警的标准处置步骤，供处置 Agent 检索引用。
 *
 * @param id 手册唯一标识
 * @param title 标题（如"服务不可用处置手册"）
 * @param applicableType 适用告警场景（自由文本，便于关键字匹配）
 * @param steps 处置步骤（换行分隔）
 * @param owner 归属团队
 * @param updatedAt 更新时间
 */
public record Runbook(
        String id,
        String title,
        String applicableType,
        String steps,
        String owner,
        Instant updatedAt) {
}
