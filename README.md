# OpsGuard —— AIOps 智能告警研判与处置 Agent 平台

> 一个 **Kafka 告警事件流 → 多 Agent 编排研判 → 处置建议 → 人工审批 → 复盘** 的
> AIOps 告警闭环 demo。基于 **Java 17 + Spring Boot 3 + Spring Cloud Alibaba(Nacos) + Spring AI**。

## 目录

1. [项目背景与目标](#一项目背景与目标)
2. [架构设计](#二架构设计)
3. [模块结构](#三模块结构)
4. [快速开始（一键运行）](#四快速开始一键运行)
5. [API 接口](#五api-接口)
6. [演示流程](#六演示流程)
7. [技术选型与演进](#七技术选型与演进)

---

## 一、项目背景与目标

监控平台每天产生海量告警，人工研判效率低、易漏判。本项目用 **Agent 编排** 打通
"告警分类 → 根因推理 → 处置建议 → 人工审批 → 复盘回流" 全闭环：

- **感知 Agent**：把原始告警分类定级（资源耗尽 / 服务不可用 / 中间件故障 / 网络异常 / 安全事件 / 数据异常；P0/P1/P2）
- **研判/处置 Agent**：依据知识库（运行手册 + 历史案例 + 服务台账）给出处置建议，高危操作进入**人工审批门**
- **报告 Agent**：生成复盘报告，成功经验回流知识库

demo 版用**规则引擎**替代 LLM（无需 Key/Docker 即可一键运行），
但**保留了完整的 Spring AI 接入点**，方便后续切换为真实 LLM。

## 二、架构设计

```
┌─────────────┐   POST /api/alerts   ┌──────────────────────────────┐
│ 告警模拟器    │ ──────────────────► │  orchestrator (8081)          │
│ alert-sim    │  (也可经 gateway)    │  感知Agent→处置Agent→报告Agent  │
└─────────────┘                      └───────────────┬──────────────┘
                                                     │ 检索知识库(可选)
                                                     ▼
                              ┌──────────────────────────────┐
                              │  knowledge (8082)             │
                              │  运行手册/历史案例/服务台账       │
                              └──────────────────────────────┘
             gateway (8080) 可由前端统一入口转发到上面各服务
```

- 服务默认**不依赖 Nacos/Kafka/Docker**（配置文件已关闭注册），本机直接 `java -jar` 即可跑。
- 生产环境（演进方向）：`Nacos` 做注册/配置中心、`Kafka` 做告警事件流、
  `pgvector` 做 RAG 向量检索、`Spring AI` 接入私有化大模型。

## 三、模块结构

| 模块 | 端口 | 职责 | 核心类 |
|---|---|---|---|
| `core-model` | - | 共享领域模型/枚举 | `AlertEvent` `AlertClassification` `IncidentRecord` `AlertType` `AlertSeverity` |
| `orchestrator` | 8081 | 编排层：感知/处置/报告 Agent + 闭环服务 | `PerceptionAgent` `DisposalAgent` `ReportAgent` `IncidentService` `AlertController` |
| `alert-simulator` | 8101 | 告警模拟器：定时/手动生成告警 | `AlertGenerator` `AlertPublisher` `SimulatorController` |
| `knowledge` | 8082 | 知识库：手册/案例/台账 + 检索 | `KnowledgeService` `KnowledgeRepository` `KnowledgeController` |
| `gateway` | 8080 | API 网关（统一入口） | `GatewayApplication` `GatewayLogFilter` |

## 四、快速开始（一键运行）

**环境要求**：JDK 17+（本机为 21），Maven 3.8+，**本机 MySQL 8**（root/123456，库 `opsguard`）。无需 Docker、无需任何 LLM Key。

### 0. 数据库准备（一次性）

服务已接入 **MySQL 持久化**。**数据库已用 root/123456 直接建好**（库 `opsguard` + 4 张表 + 中文种子数据）。
如需在全新环境重建，用下一条命令一键初始化：

```bash
mysql --default-character-set=utf8mb4 -uroot -p123456 < db\setup.sql
```

- 数据源：`orchestrator` 与 `knowledge` 均配置 `jdbc:mysql://127.0.0.1:3306/opsguard`，用户 `root`，密码 `123456`（见各模块 `application.yml`）。
- `db/setup.sql` 同时建 worker 表 `incident_record` 与知识表 `runbook` / `known_incident` / `service_asset` + 种子数据，幂等可重复执行。
- 应用启动时仍会执行模块内 `schema.sql`/`data.sql`（`IF NOT EXISTS` 幂等），与手动建库不冲突。

> 若本机 MySQL 密码不同，修改两个服务 `application.yml` 里 `spring.datasource.username/password` 即可。

### 启动方式一：在 IDEA 中分别运行各服务主类（推荐开发时用）

这是微服务标准做法：**每个服务作为独立 Spring Boot 应用运行**，各自一个 JVM、
各自的控制台彩色日志，可在 IDEA 中分别调试/停止。启动顺序无严格依赖（都连同一个 MySQL 库）。

在 IDEA 中打开各模块并运行对应主类的 `main`：

| 服务 | 端口 | 主类（右键 Run） |
|---|---|---|
| gateway | 8080 | `com.opsguard.gateway.GatewayApplication` |
| orchestrator | 8081 | `com.opsguard.orchestrator.OrchestratorApplication`（核心，必开） |
| knowledge | 8082 | `com.opsguard.knowledge.KnowledgeApplication` |
| alert-simulator | 8101 | `com.opsguard.alert.simulator.AlertSimulatorApplication` |

对应源文件路径：
- `gateway/src/main/java/com/opsguard/gateway/GatewayApplication.java`
- `orchestrator/src/main/java/com/opsguard/orchestrator/OrchestratorApplication.java`
- `knowledge/src/main/java/com/opsguard/knowledge/KnowledgeApplication.java`
- `alert-simulator/src/main/java/com/opsguard/alert/simulator/AlertSimulatorApplication.java`

> 提示：若想"两个服务同时运行"，可在 IDEA 右上角保存组合 Run Configuration，
> 或右键 `Run` 后保持进程常驻再 `Run '...'` 启动下一个。

### 启动方式二：一键全启动（start.bat，只出现一个命令行窗口）

双击 `start.bat`，自动在后台拉起 **Nacos(8848) + Kafka(9092) + 4 个业务服务**，
**只保留当前这一个命令行提示符窗口**，日志分别写入 `logs\` 下（nacos/kafka/gateway/orchestrator/knowledge/alert-simulator.log）。

```bat
# 双击运行 start.bat（前置：已打包 + 已初始化 DB + .runtime 已有 Nacos/Kafka）
start.bat
```

- **前置**：各模块已 `mvn clean package -DskipTests`；数据库已建（`db\setup.sql`）；`.runtime\nacos` 与 `.runtime\kafka` 已解压。
- **Nacos/Kafka 已纳入**：未监听时自动启动（Nacos 用 `startup.cmd`；Kafka 用 Git Bash 跑 `kafka-server-start.sh`，因 `kafka-server-start.bat` 有 Windows classpath 超长问题）。
- **停止**：在 start.bat 窗口 `Ctrl+C`，再在任务管理器结束对应的 java 进程。

> **PowerShell 备选**：若 start.bat 在你的环境有异常，可用 `start.ps1`（本机必有 PowerShell，无 cmd 批处理坑）：
> ```powershell
> powershell -ExecutionPolicy Bypass -File start.ps1
> ```

### 启动方式三（手动逐个）：分别 `java -jar`（调试用）

```bash
mvn clean package -DskipTests
java -jar orchestrator/target/orchestrator-0.1.0-SNAPSHOT.jar   # 必开，并进入"方式四"POST
java -jar knowledge/target/knowledge-0.1.0-SNAPSHOT.jar          # 可选
java -jar alert-simulator/target/alert-simulator-0.1.0-SNAPSHOT.jar  # 可选
java -jar gateway/target/gateway-0.1.0-SNAPSHOT.jar              # 可选
```

### 方式四：一条命令提交告警触发闭环

```bash
curl -X POST http://localhost:8081/api/alerts \
  -H "Content-Type: application/json" \
  -d '{"monitorId":"cpu_usage","serviceName":"user-service","rawMessage":"CPU utilization over 90%","metricName":"cpu","metricValue":95,"threshold":90}'
```

返回包含 **分类 + 定级 + 处置建议 + 是否需审批 + 复盘报告** 的完整工单 JSON。

## 五、API 接口

### orchestrator (8081) —— 告警研判
| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/api/alerts` | 提交原始告警，触发完整闭环，返回工单 |
| GET | `/api/alerts` | 列出全部工单 |
| GET | `/api/alerts/{id}` | 按 id 查询单个工单 |

### knowledge (8082) —— 知识检索
| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/knowledge/search?serviceName=&keyword=` | 综合检索，返回手册+相似案例+台账上下文 |
| GET | `/api/knowledge/runbook/{id}` | 查单个处置手册 |
| GET | `/api/knowledge/runbooks?keyword=` | 按关键字查手册列表 |

### alert-simulator (8101) —— 告警模拟
| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/simulate` | 预览下一条将推送的样例 |
| POST | `/api/simulate/push` | 手动立即推送一条，返回 orchestrator 结果 |

### gateway (8080)
- `/api/alerts/**` → 转发 orchestrator；`/api/knowledge/**` → 转发 knowledge

## 六、演示流程

1. 启动 `orchestrator`（必开）。
2. 方式 A：启动 `alert-simulator`，观察控制台定时推送并驱动闭环；或
   方式 B：用 curl POST 一条告警观察响应 JSON。
3. 观察 orchestrator 日志的关键节点：
   - `[感知Agent]` 分类结果
   - `[处置Agent]` 处置建议 + 是否需审批门
   - `[审批门]` 高危操作模拟审批通过
   - `[报告Agent]` 复盘报告生成
4. 演示不同场景：
   - **CPU 超阈** → 资源耗尽、P2、低危不建议审批、扩缩容
   - **端口不可用** → 服务不可用、P1、需审批门、回滚/重启
   - **MySQL 连接耗尽** → 中间件故障、P1、检查连接池
   - **未知告警** → 自动**升级人工**（`MANUAL_ESCALATION`）
5. 可选启动 `knowledge`，用 `curl "localhost:8082/api/knowledge/search?serviceName=order-service&keyword=mysql"` 观察知识上下文检索（手册/案例/台账均来自 MySQL）。

## 七、技术选型与演进

| 层 | 当前（已落地） | 生产演进 |
|---|---|---|
| 编排（感知/处置） | **规则引擎兜底（默认）+ Spring AI + DeepSeek v4 Flash 可切换**（`app.agent.llm-enabled` 开关，默认关） | 全量 LLM 推理 + Function Calling 真正调工具、评测对比准确率 |
| 知识库 | **MySQL 持久化**（手册/案例/台账落库 + 关键字检索） | pgvector 向量检索（相似案例、HyDE/重排）做语义检索 |
| **事件流** | **Kafka 已接通**（alert-simulator `producer` → `opsguard-alert` topic → orchestrator `@KafkaListener` 消费驱动闭环） | 告警风暴收敛、多分区/多消费者 |
| **缓存** | **Redis 已接通**（工单查询 `@Cacheable` 命中 Redis、写入 `@CacheEvict` 清除） | 分布式缓存 + 限流 |
| 注册/配置中心 | **Nacos 已接通**（本机 standalone；启动见下方说明） | 集群 + 配置中心热更新 |
| **安全** | **Spring Security + JWT 已接入**（`app.security.enabled` 开关默认关；开启后需登录换 token 鉴权） | 角色细化、审计、BCrypt 密码 |
| 时序数据 | 无 | TDengine 存监控指标曲线 |
| **前端** | **Vue3 + ECharts 告警大屏（已搭建）**：分类饼图/时序曲线/实时告警列表 + **SSE 实时推送**（`/api/alerts/stream`） | 登录页/权限联动、多页、部署到 Nginx |
| 测试 | **18 个单元/集成测试**（感知/处置/闭环/接口） | 评测集回归 + 持续集成 |

> **如何开 LLM**（DeepSeek v4 Flash，默认走规则引擎兜底）：
> 1. 设 `DEEPSEEK_API_KEY=sk-xxx`，启动 orchestrator 加 `--spring.ai.openai.enabled=true --app.agent.llm-enabled=true`
>
> **如何开 JWT 鉴权**：启动 orchestrator 加 `--app.security.enabled=true`；登录：`POST /api/auth/login`（operator/operator123 或 leader/leader123）拿 token，之后请求带 `Authorization: Bearer <token>`。
>
> **前端启动**：`cd frontend && npm install && npm run dev` → http://localhost:5173/（/api 代理到 gateway:8080）。
> **Nacos / Kafka**：见 docs/ARCHITECTURE.md 的运行时组件启动说明。

