-- =====================================================================
-- OpsGuard 知识库 种子数据 —— knowledge 模块启动时初始化
-- 使用 ON DUPLICATE KEY UPDATE 保证可重复执行（幂等）
-- =====================================================================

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
