package com.opsguard.core.model;

/**
 * 告警类型（对应感知 Agent 的分类维度）。
 * <p>说明：这是 AIOps 场景下常见的监控告警大类，感知 Agent 会把一条原始告警消息
 * 归类到其中一种。生产环境可扩展，新增类型时同步更新 PerceptionAgent 的规则即可。
 */
public enum AlertType {

    /** 资源耗尽：CPU / 内存 / 磁盘 / 连接数等达到上限 */
    RESOURCE_EXHAUSTION("资源耗尽"),

    /** 服务不可用：进程存活、接口可用性不达标，健康检查失败 */
    SERVICE_UNAVAILABLE("服务不可用"),

    /** 中间件故障：数据库 / 缓存 / 消息队列 / 网关等基础组件异常 */
    MIDDLEWARE_FAULT("中间件故障"),

    /** 网络异常：丢包率、延迟、连通性异常 */
    NETWORK_ANOMALY("网络异常"),

    /** 安全事件：登录失败、漏洞扫描、异常访问等 */
    SECURITY_EVENT("安全事件"),

    /** 数据异常：数据延迟、一致性、完整性异常 */
    DATA_ANOMALY("数据异常");

    /** 中文展示名，便于日志与前端展示 */
    private final String desc;

    AlertType(String desc) {
        this.desc = desc;
    }

    /** 中文名称，用于日志输出 */
    public String getDesc() {
        return desc;
    }
}
