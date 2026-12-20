# 远程环境说明

- 更新日期：2026-12-20
- 适用范围：FlowNex 单机演示/学习环境
- 说明：本文不含任何密钥值，凭据位置见第 5 节

## 1. 环境概览

| 项目 | 值 |
| --- | --- |
| 公网地址 | `http://123.56.56.97/` |
| 云厂商 / 地域 | 阿里云 cn-beijing，实例 `i-2ze3qm5uiv350d7gq6yj` |
| 操作系统 | Alibaba Cloud Linux 3.2104 U14.2（OpenAnolis） |
| 规格 | 2 vCPU / 1.8 GB 内存（+2 GB Swap）/ 40 GB 云盘 |
| SSH | `root@123.56.56.97`，密钥 `~/.ssh/id_ed25519`，本机别名 `my-server` |
| Docker | Engine 26.1.3，Compose v2.27.0，Buildx，存储驱动 overlay2 |
| 安全组 | 入方向仅放行 22、80 |

## 2. 目录布局

```text
/opt/flownex                  # 部署根目录（源码 + 编排 + 数据）
├── apps/
│   ├── compose.yml           # 基础编排（仓库内文件）
│   ├── compose.remote.yml    # 远程端口覆盖（服务器本地文件，不入库）
│   ├── .env                  # 生产凭据（600，不入库）
│   ├── backend/              # Spring Boot 源码，多阶段构建
│   └── web/                  # Vue 源码 + Nginx 配置
├── infra/data/
│   ├── postgres/             # 数据库数据目录（属主 70:70）
│   ├── redis/                # AOF 数据目录（属主 999:1000）
│   ├── rabbitmq/             # 队列数据目录（属主 100:101）
│   └── imports/              # CSV 导入落盘目录（属主 100:101）
├── ENVIRONMENT.md            # 含凭据的环境说明（600，仅服务器上）
├── DEPLOY-NOTES.md           # 运维速查
└── iterations/ docs/ scripts/  # 随源码同步的文档
```

辅助命令 `/usr/local/bin/flownex` 等价于 `docker compose -f compose.yml -f compose.remote.yml`（工作目录固定在 `/opt/flownex/apps`）。

## 3. 服务与端口

| 服务 | 容器 | 端口映射 | 可达范围 | 说明 |
| --- | --- | --- | --- | --- |
| web | `flownex-web-1` | `0.0.0.0:80 → 80` | 公网 | Nginx 静态站 + `/api/` 反代到 `api:8080` |
| api | `flownex-api-1` | `127.0.0.1:8080 → 8080` | 仅本机 | Spring Boot，未直接暴露公网 |
| postgres | `flownex-postgres-1` | 未发布，仅容器网络 | 内部 | PostgreSQL 17.12 |
| redis | `flownex-redis-1` | 未发布，仅容器网络 | 内部 | Redis 7.4，AOF 持久化，无密码 |
| rabbitmq | `flownex-rabbitmq-1` | `127.0.0.1:15672 → 15672` | 仅本机 | 管理台；AMQP 5672 未发布 |

公网只应存在 80（以及运维用的 22）。数据库、队列、API 都不直接对公网开放。

## 4. 访问方式

### 4.1 Web 与 API

- 浏览器直接打开 `http://123.56.56.97/`。
- API 走同域反代：`http://123.56.56.97/api/v1/...`。
- 直连后端调试需 SSH 隧道：

```bash
ssh -L 8080:127.0.0.1:8080 root@123.56.56.97
curl http://127.0.0.1:8080/api/v1/system/ping
```

### 4.2 PostgreSQL

数据库没有发布宿主机端口，三种进入方式：

```bash
# 1) 直接进容器（最常用）
flownex exec -T postgres psql -U flownex -d flownex

# 2) 执行单条 SQL
flownex exec -T postgres psql -U flownex -d flownex -c "select count(*) from oms_order;"

# 3) 一次性客户端容器（不污染现有容器，可执行 pg_dump 等）
docker run --rm --network flownex_default -e PGPASSWORD="$FLOWNEX_DB_PASSWORD" \
  postgres:17-alpine psql -h postgres -U flownex -d flownex -c "select 1;"
```

如果要用 DBeaver / DataGrip 这类图形客户端，需要临时把端口发布到本机回环，再建立隧道：

1. 在 `/opt/flownex/apps/compose.remote.yml` 的 `postgres` 服务下加 `ports: !override ["127.0.0.1:5432:5432"]`；
2. `flownex up -d postgres` 重建该容器（数据在 `infra/data/postgres`，不会丢）；
3. `ssh -L 5432:127.0.0.1:5432 root@123.56.56.97`；
4. 客户端连 `127.0.0.1:5432`，库名与用户见第 5 节。

用完把这段 `ports` 去掉并重建，保持数据库不对外。

### 4.3 RabbitMQ

管理台只监听 127.0.0.1，需要隧道：

```bash
ssh -L 15672:127.0.0.1:15672 root@123.56.56.97
# 浏览器打开 http://127.0.0.1:15672，vhost 为 /
```

AMQP 5672 未发布，容器内调试：

```bash
flownex exec -T rabbitmq rabbitmqctl list_queues name messages consumers
flownex exec -T rabbitmq rabbitmqctl list_vhosts
```

当前队列：`flownex.order.import`（1 个消费者）、`flownex.event.order`、`flownex.event.inventory`。

### 4.4 Redis

无密码、仅容器网络，一般只做状态排查：

```bash
flownex exec -T redis redis-cli ping
flownex exec -T redis redis-cli keys '*'
```

## 5. 凭据

真实密码只存在于服务器 `/opt/flownex/apps/.env`（权限 600，未入库）。查看方式：

```bash
ssh root@123.56.56.97
cat /opt/flownex/apps/.env
```

包含以下条目：

| 变量 | 用途 |
| --- | --- |
| `FLOWNEX_DB_NAME` / `FLOWNEX_DB_USER` / `FLOWNEX_DB_PASSWORD` | PostgreSQL 库名、用户、密码 |
| `FLOWNEX_RABBITMQ_USER` / `FLOWNEX_RABBITMQ_PASSWORD` | RabbitMQ 账号（管理台与 AMQP 共用） |
| `FLOWNEX_ADMIN_USERNAME` / `FLOWNEX_ADMIN_PASSWORD` | 首次启动引导的管理员账号 |

服务器上的 `/opt/flownex/ENVIRONMENT.md`（600）把同样的信息整理成了可读表格，可直接 `cat`。

约定：密码为随机生成，不入 Git、不写进镜像、不贴群聊；需要重置时改 `.env` 后重建对应容器。

## 6. 常用运维命令

```bash
flownex ps                     # 容器状态
flownex logs -f api            # 后端实时日志
flownex logs --tail=200 web    # Nginx 日志
flownex restart api            # 重启后端
flownex down                   # 停止全部（保留数据）
flownex up -d                  # 启动
flownex up -d --build          # 代码更新后重建
```

## 7. 备份与恢复

```bash
# 备份
mkdir -p /opt/backup
flownex exec -T postgres pg_dump -U flownex -d flownex -Fc \
  > /opt/backup/flownex-$(date +%F-%H%M).dump
flownex exec -T rabbitmq rabbitmqctl export_definitions /tmp/defs.json
docker cp flownex-rabbitmq-1:/tmp/defs.json /opt/backup/rabbit-defs-$(date +%F).json

# 恢复（先停 api，避免写入）
flownex stop api
cat /opt/backup/xxx.dump | flownex exec -T postgres pg_restore -U flownex -d flownex --clean --if-exists
flownex start api
```

`infra/data` 是 bind mount，整目录打包等同于数据备份，但一致性不如 `pg_dump`，热备请用 dump。

当前备份是手工执行的，没有定时任务。

## 8. 排障入口

| 现象 | 排查顺序 |
| --- | --- |
| 页面打不开 | `flownex ps` → 安全组 80 → `flownex logs web` |
| 接口 502/504 | `flownex logs api` → `flownex ps` 看 api 健康检查 |
| 登录 500 | api 日志里的 traceId → `select * from sys_operation_log order by id desc limit 20;` |
| 导入卡住 | `rabbitmqctl list_queues`、`flownex logs -f api` 搜 `order.import` |
| 磁盘占用 | `docker system df`、`du -sh /opt/flownex/infra/data/*` |

操作日志（`sys_operation_log`）里带 traceId、操作人、结果与错误码，是定位业务失败的第一入口。

## 9. 已知限制

- 单机部署，无高可用；内存 1.8 GB，构建镜像与跑集成测试时会明显吃 swap。
- 无 HTTPS，未配置域名与证书。
- 备份未自动化，RabbitMQ 未配置死信队列与告警。
- 数据目录与 `.env` 目前只存在于该服务器，没有异地副本。
