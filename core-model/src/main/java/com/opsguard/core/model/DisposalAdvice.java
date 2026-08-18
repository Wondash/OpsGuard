package com.opsguard.core.model;

import java.util.List;

/**
 * 处置 Agent 产出的处置建议。
 * <p>含建议动作、参考处置手册 ID，以及是否需要进入人工审批门
 * （高危操作如重启核心服务 / 回滚发布，必须人工确认）。
 *
 * @param suggestionText 处置建议文本（可读，供值班人员操作）
 * @param referencedRunbooks 引用的处置手册 ID（来自 knowledge 服务）
 * @param needsApproval 是否需人工审批门（高危操作=true）
 */
public record DisposalAdvice(String suggestionText, List<String> referencedRunbooks, boolean needsApproval) {

    /** 便捷构造：无需审批的简单建议 */
    public static DisposalAdvice simple(String text) {
        return new DisposalAdvice(text, List.of(), false);
    }

    /** 便捷构造：需人工审批的高危建议 */
    public static DisposalAdvice risky(String text, List<String> runbooks) {
        return new DisposalAdvice(text, runbooks, true);
    }
}
