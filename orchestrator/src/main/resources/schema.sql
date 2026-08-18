-- =====================================================================
-- OpsGuard 工单（IncidentRecord）表结构 —— 由 orchestrator 模块维护
-- 数据库：opsguard（root/123456，见 application.yml）
-- 说明：工单是"告警研判闭环"的聚合记录，采用宽表将嵌套的
--       AlertEvent / AlertClassification / DisposalAdvice
--       字段展开存储，便于查询与展示。
-- =====================================================================

CREATE TABLE IF NOT EXISTS incident_record (
    id                   VARCHAR(36)  NOT NULL COMMENT '工单唯一编号(UUID)',
    -- AlertEvent 原始告警字段
    monitor_id           VARCHAR(64)  COMMENT '监控项标识',
    service_name         VARCHAR(128) COMMENT '服务/主机名',
    raw_message          VARCHAR(1024) COMMENT '监控平台原始告警文本',
    metric_name          VARCHAR(64)  COMMENT '指标名',
    metric_value         DOUBLE       COMMENT '指标当前值',
    metric_threshold     DOUBLE       COMMENT '触发阈值',
    event_timestamp      DATETIME(3)  COMMENT '告警发生时间(UTC)',
    tags                 TEXT         COMMENT '附加标签(JSON)',
    -- AlertClassification 感知结果
    classification_type   VARCHAR(32)  COMMENT '告警类型(AlertType)',
    classification_severity VARCHAR(16) COMMENT '定级(P0/P1/P2)',
    classification_reason VARCHAR(512) COMMENT '判定依据',
    -- DisposalAdvice 处置建议
    advice_text          VARCHAR(1024) COMMENT '处置建议文本',
    advice_runbooks      VARCHAR(255) COMMENT '引用处置手册IDs(逗号分隔)',
    advice_need_approval TINYINT(1)    COMMENT '是否需人工审批门(0/1)',
    -- 报告与状态
    report               TEXT         COMMENT '复盘报告',
    status               VARCHAR(32)  NOT NULL COMMENT '生命周期状态(IncidentStatus)',
    -- 完整 IncidentRecord 无损 JSON（读写以此为准，宽列仅供 SQL 查询 / 展示）
    payload              LONGTEXT     COMMENT '完整工单对象(JSON)',
    created_at           DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at           DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_service_name (service_name),
    KEY idx_status (status),
    KEY idx_event_time (event_timestamp)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='告警研判闭环工单表';
