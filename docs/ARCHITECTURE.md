# OpsGuard 架构设计与项目结构说明

本文档详述项目**结构**、**代码组织**与**关键设计决策**，是理解与扩展本项目的入口。

## 1. 目录总览

```
OpsGuard/
├── pom.xml                      # 父工程（统一版本与模块管理）
├── README.md                    # 项目总览 / 快速开始
├── core-model/                  # 共享领域模型（零框架依赖）
│   └── src/main/java/com/opsguard/core/
│       ├── model/              # AlertType/AlertSeverity/AlertEvent/...
│       └── exception/          # OpsGuardException
├── orchestrator/                # 编排层（核心）
│   └── src/main/java/com/opsguard/orchestrator/
│       ├── OrchestratorApplication.java
│       ├── agent/              # PerceptionAgent/DisposalAgent/ReportAgent
│       ├── service/            # IncidentService（闭环编排）
│       └── web/                # AlertController
├── alert-simulator/             # 告警模拟器
│   └── src/main/java/com/opsguard/alert/simulator/
│       ├── AlertSimulatorApplication.java
│       ├── AlertGenerator.java  # 内置告警样例库
│       ├── AlertPublisher.java  # 定时推送
│       └── SimulatorController.java
├── knowledge/                   # 知识库（手册/案例/台账）
│   └── src/main/java/com/opsguard/knowledge/
│       ├── KnowledgeApplication.java
│       ├── model/              # Runbook/KnownIncident/ServiceAsset
│       ├── repository/         # KnowledgeRepository（内存）
│       ├── service/            # KnowledgeService（检索）
│       └── web/                # KnowledgeController
├── gateway/                     # API 网关
│   └── src/main/java/com/opsguard/gateway/
│       ├── GatewayApplication.java
│       └── filter/             # GatewayLogFilter
├── deploy/
│   ├── docker-compose.yml       # Nacos/Kafka/pgvector/MySQL/TDengine
│   └── nacos/README.md          # Nacos 注册/配置中心规划
└── docs/
    └── ARCHITECTURE.md          # 本文档
```

## 2. 领域模型（core-model）

| 类型 | 说明 |
|---|---|
| `AlertType` | 告警六分类枚举：资源耗尽/服务不可用/中间件故障/网络异常/安全事件/数据异常 |
| `AlertSeverity` | 定级：P0紧急/P1严重/P2一般；含 `weight()` 供排序 |
| `AlertEvent` | 原始告警（Kafka 载荷 / REST 入参）。record 紧凑构造器自动补齐 timestamp、tags |
| `AlertClassification` | 感知结果（类型 + 定级 + 依据） |
| `DisposalAdvice` | 处置建议 + 是否需人工审批门 + 引用手册 |
| `IncidentStatus` | 闭环生命周期状态机 |
| `IncidentRecord` | 聚合根：一次故障从接收→关闭的完整档案；withXxx 返回新对象（不可变） |

**核心状态机（IncidentStatus）**：
```
RECEIVED → CLASSIFIED → DISPOSAL_PENDING →(高危→)APPROVED → RESOLVED → CLOSED
                                        └──(规则无法判定─)→ MANUAL_ESCALATION
```

## 3. 编排层（orchestrator）

`IncidentService.handle(AlertEvent)` 是编排主线：

```java
接收 → ① 感知分类(PerceptionAgent) → ② 处置建议(DisposalAgent)
     → ③ 审批门判断(高危 needsApproval) → ④ 报告生成(ReportAgent) → CLOSED
```

- **感知失败 / 无法分型** → 兜底 `MANUAL_ESCALATION`，升级人工。✅ 经测试验证
- **审批门**：`DisposalAdvice.needsApproval==true` 的高危操作（重启/回滚/切流/安全隔离）模拟进入审批并通过。
- **状态机正确性**：`IncidentRecord.withAdvice()` 不会覆盖已升级人工等非早期状态。
- **MySQL 持久化**：编排过程的每个阶段（RECEIVED→CLASSIFIED→...→CLOSED）都经
  `IncidentRepository` 写入 `opsguard.incident_record`（MyBatis），进程重启后数据仍在。
  工单采用"宽表列 + `payload` JSON"双写：宽表列（service_name/status/classification 等）
  供 SQL 查询/审计，payload 存完整 `IncidentRecord` 无损还原。

### 数据访问（MyBatis）
- **orchestrator**：`IncidentMapper`（XML）+ `IncidentRepository`（注入 Spring Boot `ObjectMapper`
  以支持 Instant 等 Java 8 时间类型），`IncidentMapper.xml` 对同一工单用
  `ON DUPLICATE KEY UPDATE` 幂等刷新宽表列与 payload。
- **knowledge**：`RunbookMapper` / `KnownIncidentMapper` / `ServiceAssetMapper`（注解 @Select）
  读 `opsguard` 库三表；`ServiceAsset.upstreamDeps` 以逗号分隔 String 存储，规避 record+List 映射问题。
- **初始化**：两模块启动时执行 `schema.sql`（建表）+ `data.sql`（种子，幂等），见各模块 `application.yml`。
- 数据源统一：`jdbc:mysql://127.0.0.1:3306/opsguard`，账号 `root`，密码 `123456`。

### 感知规则（PerceptionAgent）
- **优先级**：中间件专名（mysql/redis/kafka/db...）→ 资源(mem/cpu/disk...) → 服务不可用 → 网络 → 安全 → 数据。
- 中间件判定**提前**，避免"connection pool"被误判为资源耗尽而非中间件故障。✅ 经测试修正验证
- 未命中任何规则 → 抛 `OpsGuardException` 触发升级人工。

## 4. 关键设计决策与权衡

### 为什么 demo 用规则引擎而非直接上 LLM？
- **零依赖可跑**：无 Key/Docker 即可运行，便于演示与评审。
- **确定性**：规则结果可预期，利于评测回归。
- 架构已预留 Spring AI 切入（pom 注释化依赖 + Agent 接口化），真实模型接入只需替换实现。

### 为什么服务默认关闭 Nacos/Kafka？
- demo 强调"一键可跑"；`application.yml` 里 `spring.cloud.nacos.discovery.enabled=false`。
- 生产通过 `deploy/docker-compose.yml` 拉起 Nacos/Kafka，改为 `true` 并指向地址即可。

### 为什么要用 Nacos 而非 Eureka？
- Eureka（Netflix）已进入维护模式；Nacos 是 Spring Cloud Alibaba 生态的**国内事实标准**，
  提供**注册中心 + 配置中心二合一**。详见 `deploy/nacos/README.md`。
- 简历叙事：Eureka → Nacos 的技术升级。

## 5. 演进路线（生产化）

### 已落地能力（本迭代完成）
- **Spring AI + DeepSeek 双实现**：`LlmService` 封装 `ChatModel`（OpenAI 兼容 DeepSeek v4 Flash），
  `PerceptionAgent`/`DisposalAgent` 通过 `app.agent.llm-enabled` 切换：
  - `false`（默认）：规则引擎兜底，零 Key/零网络可运行
  - `true`：LLM 推理分类/建议（返回结构化 JSON），失败抛 `OpsGuardException` 触发升级人工
  - 注意：开启需环境变量 `DEEPSEEK_API_KEY` + 启动参数 `--spring.ai.openai.enabled=true`
- **Nacos 注册中心接通**：gateway/orchestrator/knowledge discovery=true，本机 standalone Nacos
  （`.runtime/nacos`，`startup.cmd -m standalone`）健康注册；gateway 路由到各服务。
- **Kafka 事件流接通**：alert-simulator 经 `KafkaTemplate` 发 `AlertEvent` 到 topic
  `opsguard-alert`；orchestrator `AlertKafkaConsumer`（`@KafkaListener`）消费并驱动研判闭环。
- **Redis 缓存接通**：工单查询 `@Cacheable`（缓存名 `incident`，key `all`/`byId:*`）命中 Redis，
  写入 `@CacheEvict` 清除；`RedisConfig` 用 JSON 序列化支持 `Instant`/`List`。
- **Spring Security + JWT**：`app.security.enabled` 开关（默认关）。开启后 `/api/auth/login`
  登录换 token，`JwtAuthFilter` 解析 `Bearer` 注入 SecurityContext，其余接口需认证。
- **前端 Vue3 + ECharts + SSE**：`frontend/` 告警大屏（分类饼图/时序折线/实时列表/详情弹窗），
  `EventSource('/api/alerts/stream')` 订阅实时推送；`AlertNotifier` 广播闭环结果到 SSE。
- **测试**：`src/test` 下 18 个单元+集成测试（规则/LLM 双实现/审批门/升级人工/接口），`mvn test` 全绿。

### 演进路线
1. **LLM 深化**：感知/处置已可切换 LLM；下一步让 LLM 通过 Function Calling 真正调 `@Tool`，并建评测集回归对比规则 vs LLM 准确率。
2. **Kafka 增强**：已接通单 topic；下一步告警风暴收敛、去重、多分区消费者。
3. **pgvector RAG**：知识库从当前"MySQL 落库 + 关键字检索"升级为 pgvector 向量检索（相似案例、HyDE/重排），做语义级检索。
4. **TDAg/时序**：TDengine 存指标曲线，研判可查历史趋势。
5. **前端深化**：大屏已搭好；下一步登录页/权限联动、SSE 断线重连优化、多页。
6. **审批/权限/审计**：真实审批流（人工确认后再执行）+ 角色细化 + 全链路审计。
7. **评测回归**：自建"告警→标准处置"评测集 + 回归流水线，监控分类准确率/采纳率。

## 6. 测试建议

```bash
# 构建全部
mvn clean package -DskipTests

# 运行单元 + 集成测试（现有 18 个，涉及感知/处置/闭环/接口）
mvn -pl orchestrator -am test

# 启动 orchestrator 后验证（见 README 第六节）
curl -X POST http://localhost:8081/api/alerts -H "Content-Type: application/json" \
  -d '{"monitorId":"port_8080_health","serviceName":"user-service","rawMessage":"port 8080 down","metricName":"health","metricValue":0,"threshold":1}'
```
