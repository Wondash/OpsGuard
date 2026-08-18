# Nacos 配置说明

Nacos 作为微服务的 **注册中心 + 配置中心**（相对 Eureka 的一体化优势），由
`deploy/docker-compose.yml` 中的 `nacos` 服务拉起。

- 控制台：http://localhost:8848/nacos
- 客户端 gRPC 端口：9848 / 9849
- 该目录留作：集中数据文件、命名空间(namespace)初始化 SQL、配置导出备份

## 规划

1. **命名空间**：`opsguard`（production）；可用 `dev` 隔离本地调试。
2. **服务注册**：`gateway` / `orchestrator` / `knowledge` 注册到 Nacos Discovery。
3. **配置中心**（后续迭代）：各服务 `bootstrap.yml` 拉取共享配置（Kafka broker、
   PG/MySQL 连接串、TDengine 地址、模型 base-url 等），实现集中管理 + 热更新。

> 说明：因本机未安装 Docker，compose 未实际启动，属基础设施就绪占位，后续在有
> Docker 的环境一键 `docker compose -f deploy/docker-compose.yml up -d` 即可。
