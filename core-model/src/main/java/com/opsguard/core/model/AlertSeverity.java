package com.opsguard.core.model;

/**
 * 告警定级（对应互联网行业通用的 P0 / P1 / P2 分级）。
 * <p>
 * - P0（紧急）：核心链路故障，需立即处置；
 * - P1（严重）：重要功能受损，需要较快处置；
 * - P2（一般）：轻微异常，可告警级别较低或可稍后处理。
 */
public enum AlertSeverity {

    /** 紧急 */
    P0("紧急"),

    /** 严重 */
    P1("严重"),

    /** 一般 */
    P2("一般");

    private final String desc;

    AlertSeverity(String desc) {
        this.desc = desc;
    }

    public String getDesc() {
        return desc;
    }

    /**
     * 数值权重，便于排序与比较（P0 最高）。用于"优先处置"判断。
     *
     * @return 紧急=3, 严重=2, 一般=1
     */
    public int weight() {
        return switch (this) {
            case P0 -> 3;
            case P1 -> 2;
            case P2 -> 1;
        };
    }
}
