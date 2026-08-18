package com.opsguard.core.model;

/**
 * 告警处置闭环的生命周期状态。
 * <p>一条告警从进入平台到关闭，依次流转各状态。高 P 告警在处置前会经过
 * 审批门（approval gate）。
 */
public enum IncidentStatus {

    /** 已接收，待感知分类 */
    RECEIVED("已接收"),

    /** 已分类定级，待处置建议 */
    CLASSIFIED("已分类"),

    /** 已生成处置建议（高危等待人工审批） */
    DISPOSAL_PENDING("待处置"),

    /** 处置建议已通过审批，待执行 */
    APPROVED("已审批"),

    /** 已处置 */
    RESOLVED("已处置"),

    /** 生命周期关闭（已生成报告/复盘） */
    CLOSED("已关闭"),

    /** 人工接管（AI 无法判定的兜底） */
    MANUAL_ESCALATION("已升级人工");

    private final String desc;

    IncidentStatus(String desc) {
        this.desc = desc;
    }

    public String getDesc() {
        return desc;
    }
}
