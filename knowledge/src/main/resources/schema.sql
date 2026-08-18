-- =====================================================================
-- OpsGuard 知识库 表结构 —— 由 knowledge 模块维护
-- 数据库：opsguard（root/123456，见 application.yml）
-- 覆盖：处置手册(runbook) / 历史故障案例(known_incident) / 服务台账(service_asset)
-- =====================================================================

CREATE TABLE IF NOT EXISTS runbook (
    id              VARCHAR(64)  NOT NULL COMMENT '手册唯一标识(如 runbook-restart)',
    title           VARCHAR(128) NOT NULL COMMENT '标题',
    applicable_type VARCHAR(128) COMMENT '适用场景(自由文本,便于关键字)',
    steps           TEXT         COMMENT '处置步骤(换行分隔)',
    owner           VARCHAR(64)  COMMENT '归属团队',
    updated_at      DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_runbook_applicable (applicable_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='处置手册';

CREATE TABLE IF NOT EXISTS known_incident (
    id          VARCHAR(64)  NOT NULL COMMENT '案例唯一标识',
    title       VARCHAR(256) NOT NULL COMMENT '案例标题',
    symptom     TEXT         COMMENT '现象描述',
    root_cause  TEXT         COMMENT '根因分析',
    resolution  TEXT         COMMENT '处置/修复步骤',
    closed_at   DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '关闭时间',
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='历史故障案例';

CREATE TABLE IF NOT EXISTS service_asset (
    service_name  VARCHAR(128) NOT NULL COMMENT '服务名(与告警 serviceName 对齐)',
    service_type  VARCHAR(32)  COMMENT '服务类型(微服务/中间件/基础设施)',
    owner         VARCHAR(64)  COMMENT '负责人/团队',
    upstream_deps VARCHAR(512) COMMENT '上游依赖(逗号分隔)',
    business_line VARCHAR(64)  COMMENT '业务线',
    PRIMARY KEY (service_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='服务台账';
