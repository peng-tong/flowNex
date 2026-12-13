# 测试文档

- 迭代编号：iteration-001
- 版本号：v0.1.0
- 日期：2026-12-13
- 状态：待确认
- 对应需求：[requirements.md](requirements.md)
- 对应技术文档：[technical.md](technical.md)

## 1. 测试范围

本迭代已完成首版 ERP + WMS + OMS 最小业务闭环测试：

- 认证、用户、角色与服务端权限。
- 仓库、库位、商品、SKU、供应商主数据。
- 采购单提交、审核、分批收货、库位上架和采购完成。
- 库存余额、占用、可用量、库存流水和库存调整。
- 手工订单、模拟渠道订单、库存分配、拣货前取消和库存不足拦截。
- 拣货任务开始、复核完成、订单转已拣货、发货和重复发货幂等。
- CSV 上传、outbox、RabbitMQ 异步消费、批次状态、行级错误和订单去重。
- Docker Compose 五服务启动、健康检查、持久化导入目录和队列消费者。
- Codex 内嵌浏览器最低限度冒烟，不展开 Web 自动化回归。

测试环境：

- Java 21
- Spring Boot 3.5.6
- PostgreSQL 17
- Redis 7.4
- RabbitMQ 4
- Testcontainers 2.0.2
- Docker Engine 29.0.1
- Node.js 22、Vue 3.5、Vite 8、Ant Design Vue 4

## 2. 功能测试

### 2.1 认证与权限

| 用例编号 | 对应需求 | 测试内容 | 预期结果 | 状态 |
| --- | --- | --- | --- | --- |
| AUTH-T-001 | FR-AUTH-001 | 管理员使用正确密码登录 | 返回 200 和非空令牌 | 通过 |
| AUTH-T-002 | FR-AUTH-001 | 使用错误密码登录 | 返回 401 和 AUTH_INVALID_CREDENTIALS | 通过 |
| AUTH-T-003 | FR-AUTH-004 | 停用用户使用正确密码登录 | 返回 401，不签发令牌 | 通过 |
| AUTH-T-004 | FR-AUTH-001 | 未登录访问当前用户接口 | 返回 401 和 AUTH_NOT_LOGGED_IN | 通过 |
| AUTH-T-005 | FR-AUTH-001 | 登录后读取当前用户 | 返回管理员、角色和权限集合 | 通过 |
| AUTH-T-006 | FR-AUTH-001 | 退出后复用旧令牌 | 返回 401 | 通过 |
| AUTH-T-007 | FR-AUTH-002 | 重复执行管理员初始化 | 只保留一个 admin 用户 | 通过 |
| AUTH-T-008 | 密码安全 | 检查管理员密码存储 | 只保存 BCrypt 哈希 | 通过 |
| AUTH-T-009 | 参数校验 | 提交空白用户名 | 返回 400、字段错误和 traceId | 通过 |
| AUTH-T-010 | 可观测性 | 请求携带 X-Trace-Id | 响应头与错误体回传相同 traceId | 通过 |
| USER-T-001 | FR-AUTH-002 | 管理员创建采购员 | 创建成功并分配 PURCHASER | 通过 |
| USER-T-002 | FR-AUTH-003 | 采购员访问用户管理接口 | 返回 403 | 通过 |
| USER-T-003 | FR-AUTH-002 | 创建重复账号 | 返回 409 和 USER_USERNAME_EXISTS | 通过 |
| USER-T-004 | FR-AUTH-004 | 停用已登录用户 | 旧会话立即失效 | 通过 |
| USER-T-005 | FR-AUTH-002 | 管理员停用自己 | 返回 409 和 USER_ADMIN_PROTECTION | 通过 |
| USER-T-006 | FR-AUTH-002 | 查询可分配角色 | 返回三个基础角色 | 通过 |

### 2.2 主数据、采购和库存

| 用例编号 | 对应需求 | 测试内容 | 预期结果 | 状态 |
| --- | --- | --- | --- | --- |
| MD-T-001 | FR-MD-001 至 FR-MD-007 | 创建仓库、库位、商品、SKU 和供应商 | 编码、名称和状态正确保存 | 通过 |
| MD-T-002 | FR-MD-003 至 FR-MD-005 | 仓库内库位编码、商品编码、SKU 编码/条码唯一 | 重复数据返回稳定冲突错误 | 通过 |
| MD-T-003 | FR-MD-006 | 编辑主数据状态 | 可启用或停用，不提供物理删除 | 通过 |
| PUR-T-001 | FR-PUR-001 至 FR-PUR-003 | 创建、提交、审核采购单 | 状态依次为 DRAFT、PENDING_APPROVAL、APPROVED | 通过 |
| PUR-T-002 | FR-PUR-006 至 FR-PUR-008 | 分批收货并指定目标库位 | 生成收货单、增加库存并写入采购入库流水 | 通过 |
| PUR-T-003 | FR-PUR-007 | 收满全部采购数量 | 采购单自动变为 COMPLETED | 通过 |
| PUR-T-004 | FR-PUR-007 | 收货数量超过剩余待收量 | 返回冲突，库存不变 | 通过 |
| INV-T-001 | FR-INV-001 至 FR-INV-003 | 查询库位库存和采购入库流水 | 在库、占用、可用和流水前后值一致 | 通过 |
| INV-T-002 | FR-INV-004 | 订单分配库存 | 指定库位占用增加、可用量减少 | 通过 |
| INV-T-003 | FR-INV-004 | 订单取消 | 释放全部占用，库存不减少 | 通过 |
| INV-T-004 | FR-INV-004 | 订单发货 | 在库与占用同时减少，并写入发货流水 | 通过 |
| INV-T-005 | FR-INV-005 | 管理员执行正负库存调整 | 必须填写原因，过账后余额和流水一致 | 通过 |

### 2.3 OMS、WMS 与异步导入

| 用例编号 | 对应需求 | 测试内容 | 预期结果 | 状态 |
| --- | --- | --- | --- | --- |
| OMS-T-001 | FR-OMS-001 | 手工创建订单 | 生成订单号、明细和待分配状态 | 通过 |
| OMS-T-002 | FR-OMS-003 | 生成模拟渠道订单 | 自动生成唯一模拟外部单号 | 通过 |
| OMS-T-003 | FR-OMS-004 | 重复渠道与外部订单号建单/导入 | 不创建重复订单 | 通过 |
| OMS-T-004 | FR-OMS-005 | 订单使用无效 SKU 或非正数量 | 返回校验错误，不建单 | 通过 |
| OMS-T-005 | FR-OMS-008 | 已分配订单取消 | 释放占用并变为 CANCELLED | 通过 |
| OMS-T-006 | FR-OMS-009 | 开始拣货后取消订单 | 返回冲突，不释放占用 | 通过 |
| OMS-T-007 | FR-OMS-002 | 上传含有效行和无效行的 UTF-8 CSV | 创建有效订单，记录具体失败行号和错误码 | 通过 |
| OMS-T-008 | FR-OMS-004 | 重复导入相同订单文件 | 批次失败，订单总数不增加 | 通过 |
| WMS-T-001 | FR-WMS-001、FR-WMS-002 | 订单分配后查询拣货任务 | 生成含订单、SKU、库位和应拣数量的任务 | 通过 |
| WMS-T-002 | FR-WMS-003、FR-WMS-004 | 开始任务并按应拣数量完成复核 | 任务已拣货，订单变为 PICKED | 通过 |
| WMS-T-003 | FR-WMS-006 至 FR-WMS-008 | 回填承运商和物流单号并发货 | 生成唯一发货记录，订单变为 SHIPPED | 通过 |
| WMS-T-004 | FR-WMS-007 | 重复提交相同发货请求 | 返回原发货单，库存和流水不重复变化 | 通过 |
| WMS-T-005 | FR-WMS-006 | 使用已被其他订单占用的物流单号 | 返回冲突，不重复发货 | 通过 |
| CSV-T-001 | FR-OMS-002 | 上传文件后 outbox 投递到 RabbitMQ | 队列消费者处理批次 | 通过 |
| CSV-T-002 | 技术文档 8.4 | 重复消费同一消息 ID | sys_consumed_message 保证只成功执行一次 | 通过 |

### 2.4 系统与 Web 冒烟

| 用例编号 | 测试内容 | 预期结果 | 状态 |
| --- | --- | --- | --- |
| SYS-T-001 | 调用系统状态接口 | API、PostgreSQL、Redis、RabbitMQ 全部 UP | 通过 |
| DOCKER-T-001 | 重建并启动 Compose | 五个服务全部 healthy | 通过 |
| DOCKER-T-002 | 检查导入持久化目录 | 容器内 `/app/imports` 与宿主目录挂载正常 | 通过 |
| DOCKER-T-003 | 检查 RabbitMQ 队列 | 导入队列存在且连接 1 个消费者 | 通过 |
| WEB-T-001 | Codex 内嵌浏览器登录 | 进入运营工作台，无空白或遮挡 | 通过 |
| WEB-T-002 | 工作台与主数据页最小冒烟 | 模块状态、表格、筛选和新建入口正常渲染 | 通过 |

## 3. 自动化测试结果

后端全量测试：

```powershell
scripts\mvn.ps1 -f apps\backend\pom.xml test
```

```text
Tests run: 40, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

其中新增业务集成测试 `BusinessFlowTest`：

```text
Tests run: 4, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

覆盖内容：

- 主数据创建、采购提交/审核/收货、库存余额和流水。
- 订单分配、库存不足、取消和开始拣货后禁止取消。
- 拣货、复核、发货、重复发货幂等。
- RabbitMQ CSV 导入、行级错误和重复导入。
- 采购员基础角色越权拦截。

前端构建：

```powershell
pnpm -C apps\web build
```

```text
vue-tsc --noEmit
vite build
5405 modules transformed
built successfully
```

## 4. 回归测试

回归范围覆盖数据库迁移、数量规则、库存策略、采购收货规则、订单状态规则、系统公开接口、认证会话、用户管理和服务端权限。

回归理由：

- 新增主数据、采购、库存、订单、履约和导入代码共享数据库事务与外键，可能影响原有状态规则。
- 新增 RabbitMQ 监听器和 scheduled outbox relay 会改变 Spring 上下文启动过程。
- 新增前端路由和权限组合可能影响原有菜单过滤及未授权跳转。
- 新增 Docker 导入卷可能影响 API 容器启动和文件权限。

| 回归编号 | 回归内容 | 状态 |
| --- | --- | --- |
| REG-001 | Quantity 正数约束 | 通过 |
| REG-002 | StockPosition 可用量和占用约束 | 通过 |
| REG-003 | 多库位确定性分配与库存不足整体失败 | 通过 |
| REG-004 | 采购分批收货、超收和完成状态 | 通过 |
| REG-005 | 订单拣货前取消和开始拣货后禁止取消 | 通过 |
| REG-006 | 系统 Ping 与状态接口保持公开可用 | 通过 |
| REG-007 | Flyway 核心迁移和数据库约束 | 通过 |
| REG-008 | 登录、退出、会话恢复和 traceId | 通过 |
| REG-009 | 用户创建、密码哈希、停用会话失效 | 通过 |
| REG-010 | 采购员服务端权限 403 与管理员自锁保护 | 通过 |
| REG-011 | 前端 TypeScript 检查和生产构建 | 通过 |
| REG-012 | Docker 五服务健康检查 | 通过 |
| REG-013 | Codex 内嵌浏览器登录、工作台和主数据页 | 通过 |

## 5. 运行验证

系统地址：

```text
http://localhost:8088
```

本地默认账号：

```text
admin / flownex_dev_admin
```

Docker 状态：

```text
flownex-postgres-1  healthy
flownex-redis-1     healthy
flownex-rabbitmq-1  healthy
flownex-api-1       healthy
flownex-web-1       healthy
```

RabbitMQ：

```text
flownex.order.import    0 messages / 1 consumer
flownex.event.order     0 messages / 0 consumers
flownex.event.inventory 0 messages / 0 consumers
```

数据库当前保持干净初始状态，仅包含引导管理员账号，outbox 无积压。

## 6. 已知限制与待确认项

- 首版不接真实淘宝、京东、抖店、Shopify 等平台，CSV 和模拟渠道是平台数据入口。
- 不包含退货、售后、物流轨迹、多仓调拨、财务和平台 Webhook。
- RabbitMQ 死信管理、人工重试和重放页面未纳入本迭代。
- 测试文档等待用户确认；用户确认后本迭代才按完成标准收尾。
