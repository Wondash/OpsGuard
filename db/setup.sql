-- =====================================================================
-- OpsGuard 数据库一键初始化脚本
-- 用法（Windows）：
--   mysql -uroot -p123456 < db\setup.sql
--   （或 mysql -uroot -p --default-character-set=utf8mb4 < db\setup.sql）
--
-- 功能：创建 opsguard 库 + 建全部表（工单/手册/案例/台账）+ 中文种子数据
-- 全部使用 IF NOT EXISTS / ON DUPLICATE，幂等，可重复执行。
-- =====================================================================

-- 1. 建库（utf8mb4 支持中文）
CREATE DATABASE IF NOT EXISTS opsguard CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE opsguard;

-- ===================== 工单表（orchestrator） =====================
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

-- ============================ 处置手册 ============================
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

-- ============================ 历史案例 ============================
CREATE TABLE IF NOT EXISTS known_incident (
    id          VARCHAR(64)  NOT NULL COMMENT '案例唯一标识',
    title       VARCHAR(256) NOT NULL COMMENT '案例标题',
    symptom     TEXT         COMMENT '现象描述',
    root_cause  TEXT         COMMENT '根因分析',
    resolution  TEXT         COMMENT '处置/修复步骤',
    closed_at   DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '关闭时间',
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='历史故障案例';

-- ============================ 服务台账 ============================
CREATE TABLE IF NOT EXISTS service_asset (
    service_name  VARCHAR(128) NOT NULL COMMENT '服务名(与告警 serviceName 对齐)',
    service_type  VARCHAR(32)  COMMENT '服务类型(微服务/中间件/基础设施)',
    owner         VARCHAR(64)  COMMENT '负责人/团队',
    upstream_deps VARCHAR(512) COMMENT '上游依赖(逗号分隔)',
    business_line VARCHAR(64)  COMMENT '业务线',
    PRIMARY KEY (service_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='服务台账';

-- ============================ 种子数据 ============================
-- 处置手册（5 条）
INSERT INTO runbook (id, title, applicable_type, steps, owner) VALUES
('runbook-restart',          '服务不可用处置手册', 'service unavailable',
 '1.确认进程存活(ps/curl 探活)\n2.若进程死,拉取最近日志看崩溃原因\n3.重启实例并观察恢复\n4.若由发布引入,执行回滚\n5.恢复后核对监控',
 'SRE'),
('runbook-resource-hotspot', '资源热点处置手册',   'cpu mem disk hotspot',
 '1.定位资源占用Top进程\n2.评估扩容/清理\n3.热点进程重启或横向扩容\n4.若持续,升级相应团队处理',
 'SRE'),
('runbook-mw-switch',        '中间件切流手册',     'middleware switch failover',
 '1.确认影响面与依赖方\n2.切换备用集群\n3.核对连接数与流量\n4.主集群恢复后再切回',
 'DBA'),
('runbook-security-isolate', '安全事件隔离手册',   'security isolate block',
 '1.立即隔离源IP/账号\n2.导出审计日志\n3.触发安全专责处置\n4.评估影响并加固',
 '安全'),
('runbook-data-check',       '数据异常核对手册',   'data delay inconsistency',
 '1.核对消费位点(lag)\n2.检查同步链路与主从\n3.定位积压源并修复\n4.补偿数据缺口',
 '数据组')
ON DUPLICATE KEY UPDATE title=VALUES(title);

-- 历史故障案例（2 条）
INSERT INTO known_incident (id, title, symptom, root_cause, resolution) VALUES
('inc-001', 'MySQL 连接池耗尽导致下单不可用',
 'mysql pool exhausted, order service timeout',
 '应用层无连接释放,连接池占满,请求全部阻塞',
 '定位慢SQL + 增加连接释放兜底,重启连接池实例,联系 DBA 扩容'),
('inc-002', 'Kafka 消费积压导致数据延迟',
 'kafka lag, data delay, consumer stuck',
 'consumer 端反序列化异常导致消费线程阻塞',
 '修复反序列化bug,重置并扩consumer分区并行度,追平lag')
ON DUPLICATE KEY UPDATE title=VALUES(title);

-- 服务台账（5 条）
INSERT INTO service_asset (service_name, service_type, owner, upstream_deps, business_line) VALUES
('user-service',   '微服务',   '业务组A', 'mysql-master,redis',       '交易'),
('order-service',  '微服务',   '业务组A', 'user-service,mysql-master,kafka-cluster', '交易'),
('mysql-master',   '中间件',   'DBA',     '',                        '基础设施'),
('kafka-cluster',  '中间件',   '数据组',   '',                        '基础设施'),
('gateway',        '微服务',   'SRE',     'user-service,order-service','基础设施')
ON DUPLICATE KEY UPDATE owner=VALUES(owner);
