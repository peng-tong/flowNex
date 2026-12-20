# 技术文档

- 迭代编号：iteration-001
- 版本号：v0.1.0
- 日期：2026-12-12
- 状态：已确认
- 项目：FlowNex ERP + WMS + OMS
- 对应需求：[requirements.md](requirements.md)

## 1. 技术目标

本迭代使用模块化单体架构完成首版业务闭环，重点保证：

- 采购、库存、订单和履约模块边界清晰。
- 库存分配、收货、取消和发货在并发下保持一致。
- 使用 RabbitMQ 承载异步导入和领域事件，但不以消息消费作为库存正确性的前提。
- 前后端使用同一套 OpenAPI 契约，减少重复接口代码。
- 通过 Docker Compose 形成可重复启动和验证的开发、测试及单机部署环境。

首版容量目标为：1 万以内 SKU、每天 500 单以内、单仓单机部署。

## 2. 总体架构

### 2.1 架构风格

采用前后端分离的模块化单体：

```text
Browser
   │
   ▼
Nginx
├── Vue 静态资源
└── /api/v1 → Spring Boot
                    │
                    ├── PostgreSQL
                    ├── Redis
                    └── RabbitMQ
```

首版不拆分微服务，不引入 Kubernetes。模块边界通过包结构、应用服务接口和 ArchUnit 测试约束。

### 2.2 仓库结构

```text
flowNex/
├── apps/
│   ├── backend/
│   │   ├── pom.xml
│   │   └── src/
│   ├── web/
│   │   ├── package.json
│   │   └── src/
│   └── compose.yml
├── infra/
│   ├── nginx/
│   └── data/
├── iterations/
└── docs/
```

生成或临时数据不提交：`target/`、`node_modules/`、`dist/`、日志、上传文件和数据库卷。

## 3. 技术栈

| 层级 | 技术 |
| --- | --- |
| 后端语言 | Java 21 LTS |
| 后端框架 | Spring Boot 3.5.x |
| 构建工具 | Maven |
| 数据访问 | MyBatis Plus + 显式 SQL |
| 数据库 | PostgreSQL 17 |
| 数据迁移 | Flyway |
| 认证授权 | Sa-Token + BCrypt |
| 消息队列 | RabbitMQ 4.x + Spring AMQP |
| 缓存与会话 | Redis 7.x + Spring Data Redis |
| 接口文档 | springdoc-openapi |
| 对象转换 | MapStruct |
| 参数校验 | Jakarta Validation |
| 后端测试 | JUnit 5、Testcontainers、ArchUnit |
| 前端框架 | Vue 3 + Vite + TypeScript |
| 前端脚手架 | Vben Admin |
| UI 组件 | Ant Design Vue |
| 包管理 | pnpm |
| 前端测试 | Vitest、Playwright |
| 部署 | Docker Compose + Nginx |

依赖使用上述框架的当前稳定兼容版本，并在首次脚手架提交时锁定到具体版本。不得同时使用多套职责重复的框架。

## 4. 后端模块设计

### 4.1 包结构

```text
com.flownex
├── auth
│   ├── api
│   ├── application
│   ├── domain
│   └── infrastructure
├── masterdata
├── procurement
├── inventory
├── order
├── fulfillment
└── shared
```

每个业务模块内部按以下职责分层：

- `api`：REST 控制器、请求和响应对象。
- `application`：用例编排、事务边界和权限校验入口。
- `domain`：业务规则、状态转换和领域对象。
- `infrastructure`：MyBatis Mapper、消息发布和外部适配。

### 4.2 模块职责

| 模块 | 职责 |
| --- | --- |
| `auth` | 用户、角色、权限、登录、会话和密码 |
| `masterdata` | 组织、仓库、库位、商品、SKU、供应商 |
| `procurement` | 采购单、审核、分批收货 |
| `inventory` | 库存余额、库存流水、占用、释放、扣减和调整 |
| `order` | 订单创建、CSV 导入、模拟渠道和订单状态 |
| `fulfillment` | 拣货任务、复核、发货 |
| `shared` | 通用异常、响应、审计字段、分页、单据号、outbox 基础设施 |

### 4.3 模块协作规则

- 控制器不得直接调用其他模块的 Mapper。
- 跨模块写操作通过目标模块的 Application Service 完成。
- 模块不得直接修改其他模块拥有的数据表。
- 采购收货调用库存入库能力；订单分配调用库存占用能力；履约发货调用库存出库能力。
- 跨模块共享尽量使用稳定 ID 和明确命令对象，不共享可随意修改的数据库实体。
- 使用 ArchUnit 验证模块依赖方向，禁止循环依赖。

没有绝对必要的跨模块事务保持在同一数据库本地事务中；首版不引入分布式事务。

## 5. 前端设计

### 5.1 基础方案

- 基于 Vben Admin 初始化项目，只保留布局、路由、权限、请求、主题和基础工程能力。
- 删除不使用的演示页面和演示数据。
- 页面按 `auth`、`masterdata`、`procurement`、`inventory`、`order`、`fulfillment` 分目录。
- 使用 Ant Design Vue 的表格、表单、弹窗、抽屉、状态标签和上传组件。
- 会话信息与用户偏好的全局状态使用 Pinia；页面业务数据以服务端数据为准。

### 5.2 API 类型与请求

- 后端提供 OpenAPI JSON。
- 前端通过 OpenAPI 生成请求类型和客户端方法。
- 禁止手写与后端重复的大段请求、响应 TypeScript 类型。
- API 请求层统一处理认证头、错误消息、追踪 ID 和登录失效。

### 5.3 页面组织

| 页面组 | 核心页面 |
| --- | --- |
| 认证 | 登录、当前用户信息 |
| 系统管理 | 用户、角色、权限分配 |
| 主数据 | 组织、仓库、库位、商品、SKU、供应商 |
| 采购 | 采购单列表、采购单详情、审核、收货 |
| 库存 | 库位库存、库存流水、库存调整 |
| 订单 | 订单列表、手工建单、CSV 导入、订单详情 |
| 履约 | 拣货任务、复核、发货 |
| 运维 | 导入批次、死信消息查看和重放 |

列表页必须支持服务端分页和筛选。状态不得只使用颜色表达，必须同时显示文字。

## 6. 数据库设计

### 6.1 通用约定

- 表和字段使用 `snake_case`，Java 字段使用 `camelCase`。
- 主键使用数据库生成的 `BIGINT`；前端通过字符串传递 ID，避免 JavaScript 精度问题。
- 时间字段使用 PostgreSQL `timestamptz`。
- 金额使用 `NUMERIC(18,2)`。
- 首版数量使用 `BIGINT`，只允许整数。
- 主数据使用状态字段控制启停，不物理删除已被业务引用的数据。
- 已生效业务单据不物理删除，通过状态和冲正/调整流程处理。
- 所有业务表包含 `created_at`、`updated_at`、`created_by`、`updated_by`。
- 单据内部 ID 与业务单号分离；业务单号由服务端生成并建立唯一索引。

### 6.2 核心表

#### 权限

- `sys_user`：登录名、密码哈希、显示名、状态。
- `sys_role`：角色编码、名称、状态。
- `sys_user_role`：用户与角色关系。
- `sys_permission`：权限编码和说明。
- `sys_role_permission`：角色与权限关系。

#### 主数据

- `md_org`：组织编码、名称、状态。
- `md_warehouse`：组织、仓库编码、名称、状态。
- `md_location`：仓库、库位编码、名称、状态。
- `md_product`：商品编码、名称、状态。
- `md_sku`：商品、SKU 编码、名称、规格、条码、单位、状态。
- `md_supplier`：供应商编码、名称、联系人、电话、状态。

仓库编码在组织内唯一，库位编码在仓库内唯一，商品、SKU、条码和供应商编码全局唯一。

#### 采购

- `pur_order`：业务单号、供应商、仓库、状态、提交人、审核人、审核时间。
- `pur_order_line`：采购单、SKU、采购数量、累计收货数量、采购单价。
- `pur_receipt`：收货单号、采购单、仓库、状态、收货人、收货时间。
- `pur_receipt_line`：收货单、采购单行、SKU、实收数量、目标库位。

采购单状态：`DRAFT`、`PENDING_APPROVAL`、`APPROVED`、`RECEIVING`、`COMPLETED`、`REJECTED`、`CANCELLED`。

#### 库存

- `inv_stock`：SKU、仓库、库位、在库数量、占用数量、版本号。
- `inv_ledger`：流水类型、SKU、仓库、库位、数量增量、变动前在库数量、变动后在库数量、来源单据类型、来源单据号、操作人、时间。
- `inv_adjustment`：调整单号、原因、状态、操作人。
- `inv_adjustment_line`：SKU、库位、调整数量。

`inv_stock` 对 `sku_id + warehouse_id + location_id` 建立唯一约束，并添加：

```sql
CHECK (on_hand_qty >= 0)
CHECK (allocated_qty >= 0)
CHECK (allocated_qty <= on_hand_qty)
```

#### 订单

- `oms_order`：渠道标识、外部订单号、订单状态、收件人信息、创建来源。
- `oms_order_line`：订单、SKU、购买数量、已分配数量、已发货数量。
- `oms_import_batch`：文件名、存储路径、批次状态、总行数、成功数、失败数、错误摘要。
- `oms_import_error`：批次、原始行号、错误码、错误信息、脱敏后的原始内容。

`oms_order` 对 `channel_code + external_order_no` 建立唯一约束。

订单状态：`PENDING_ALLOCATION`、`ALLOCATED`、`PICKING`、`PICKED`、`SHIPPED`、`CANCELLED`。

#### 履约

- `ff_allocation`：订单行、SKU、库位、分配数量、已拣数量、状态。
- `ff_pick_task`：订单、SKU、库位、应拣数量、已拣数量、任务状态。
- `ff_shipment`：订单、承运商、物流单号、发货人、发货时间。

`ff_shipment.order_id` 唯一，确保一个订单只能产生一条成功发货记录；物流单号非空时唯一。

#### 消息与幂等

- `sys_outbox_event`：事件 ID、事件类型、版本、负载、状态、重试次数、下次重试时间、发布时间。
- `sys_consumed_message`：消息 ID、消费者名称、处理时间、结果。

### 6.3 索引要求

- 所有业务单号、编码和幂等组合建立唯一索引。
- 订单列表按状态、创建时间、渠道和外部订单号建立组合索引。
- 采购单列表按状态、供应商和创建时间建立组合索引。
- 库存流水按 SKU、仓库、库位和创建时间建立组合索引。
- outbox 按状态和下次重试时间建立索引，消费者幂等表对消息 ID 和消费者建立唯一索引。

## 7. 核心业务事务

### 7.1 采购收货

单个数据库事务内完成：

1. 锁定采购单和采购行。
2. 校验状态、剩余可收数量和目标库位。
3. 创建收货单及收货行。
4. 更新采购行累计收货数量。
5. 锁定 `inv_stock`，增加在库数量。
6. 追加库存入库流水。
7. 更新采购单状态。
8. 写入 `PURCHASE_RECEIVED` 和 `INVENTORY_CHANGED` outbox 事件。

### 7.2 订单库存分配

单个数据库事务内完成：

1. 锁定订单，校验状态为待分配。
2. 按订单行汇总 SKU 需求。
3. 按固定库位顺序查询库存，并使用 `SELECT ... FOR UPDATE` 锁定候选库存行。
4. 仅使用 `on_hand_qty - allocated_qty` 计算可用量。
5. 足够时按库位创建分配记录并增加占用数量。
6. 任一 SKU 不足时整个事务回滚。
7. 订单更新为已分配。
8. 写入订单和库存事件。

库存锁定顺序固定为 `warehouse_id, location_id`，避免不同订单以相反顺序锁定造成死锁。

### 7.3 取消订单

仅允许在订单尚未进入拣货时执行。事务内锁定订单和分配记录，释放对应库存占用，更新订单状态，并写入 outbox 事件。

### 7.4 拣货与发货

- 开始拣货时锁定订单，校验状态并改为拣货中。
- 拣货明细必须按应拣数量完成，首版不支持少拣后部分发货。
- 复核成功后订单进入已拣货状态。
- 发货事务锁定订单、分配记录和库存行，校验未重复发货，填写物流信息。
- 发货时减少在库和占用数量，追加库存出库流水，更新订单状态并写入发货事件。
- `ff_shipment.order_id` 唯一约束和事务状态校验共同保证幂等。

## 8. RabbitMQ 与 Outbox

### 8.1 Exchange 与队列

| 名称 | 类型 | 用途 |
| --- | --- | --- |
| `flownex.domain` | topic exchange | 业务领域事件 |
| `flownex.order.import` | queue | CSV 导入任务 |
| `flownex.event.order` | queue | 订单事件订阅 |
| `flownex.event.inventory` | queue | 库存事件订阅 |
| `flownex.retry` | queue | 延迟重试 |
| `flownex.dead-letter` | queue | 死信消息 |

事件路由键使用 `order.created`、`order.cancelled`、`order.shipped`、`inventory.changed`、`purchase.received` 等稳定名称。

### 8.2 事件信封

```json
{
  "eventId": "uuid",
  "eventType": "order.created",
  "eventVersion": 1,
  "occurredAt": "2026-12-12T10:00:00Z",
  "aggregateType": "ORDER",
  "aggregateId": "123",
  "traceId": "trace-id",
  "payload": {}
}
```

### 8.3 可靠发布

1. 业务事务同时写入 `sys_outbox_event`。
2. 定时 relay 使用 `FOR UPDATE SKIP LOCKED` 获取待发布事件。
3. 开启 RabbitMQ publisher confirm，发布成功后标记事件已发布。
4. 发布失败时增加重试次数并计算下次重试时间。
5. 超过最大重试次数的消息移动到人工处理状态，不删除原始事件。

### 8.4 幂等消费

- 每个消费者在同一事务中检查并写入 `sys_consumed_message`。
- 消费者名称和消息 ID 建立唯一约束。
- 已成功消费的消息直接确认，不重复执行。
- 消费异常时回滚，按策略进入重试队列。
- 超过最大重试次数进入死信队列，管理员可查看并重放。

### 8.5 CSV 异步导入

1. 前端上传 UTF-8 CSV，后端限制文件大小和最大行数。
2. 文件保存到 Docker 持久化卷，创建 `oms_import_batch`。
3. 业务事务写入导入任务事件。
4. worker 分块解析，每行校验渠道、外部订单号、SKU、数量和收件信息。
5. 有效订单按批次事务创建；重复订单按幂等规则跳过并记录原因。
6. 无效行写入 `oms_import_error`，文件中敏感信息做最小化保存。
7. 批次最终状态为成功、部分成功或失败，并记录处理数量。

默认限制在实现时集中配置：文件最大 10 MB，最多 10000 行，单块 100 行。

## 9. API 设计

### 9.1 约定

- API 前缀为 `/api/v1`。
- 使用 REST 风格资源路径。
- 请求和响应使用 JSON，CSV 上传使用 `multipart/form-data`。
- 成功响应包含 `data`；失败响应包含稳定错误码、消息、可选字段错误和 `traceId`。
- 列表接口使用 `page`、`pageSize`、排序和明确筛选参数。
- 所有写接口进行服务端权限与业务状态校验。
- 时间按 ISO 8601 传输，数据库使用 `timestamptz`。

### 9.2 主要资源

```text
POST   /auth/login
POST   /auth/logout
GET    /auth/me

GET    /users
POST   /users
PUT    /users/{id}
GET    /roles

GET    /warehouses
POST   /warehouses
GET    /locations
POST   /locations
GET    /products
POST   /products
GET    /skus
POST   /skus
GET    /suppliers
POST   /suppliers

GET    /purchase-orders
POST   /purchase-orders
POST   /purchase-orders/{id}/submit
POST   /purchase-orders/{id}/approve
POST   /purchase-orders/{id}/reject
POST   /purchase-orders/{id}/cancel
POST   /purchase-orders/{id}/receipts

GET    /inventory/stocks
GET    /inventory/ledger
POST   /inventory/adjustments

GET    /orders
POST   /orders
POST   /orders/{id}/cancel
POST   /orders/{id}/allocate
POST   /orders/imports
GET    /orders/imports
GET    /orders/imports/{id}

GET    /pick-tasks
POST   /pick-tasks/{id}/start
POST   /pick-tasks/{id}/complete
POST   /orders/{id}/ship

GET    /operations/dead-letters
POST   /operations/dead-letters/{id}/replay
```

具体请求字段以 OpenAPI 和数据库设计为准，前端类型由 OpenAPI 生成。

## 10. 认证、权限与安全

- Sa-Token 使用 `Authorization: Bearer <token>`。
- 登录会话存储在 Redis，支持过期和管理员停用用户后使会话失效。
- 密码使用 BCrypt 哈希，禁止记录明文密码。
- 权限编码采用 `resource:action`，例如 `order:create`、`inventory:adjust`。
- 接口权限通过注解或统一拦截校验，前端菜单权限只用于体验优化，不作为安全边界。
- Nginx 负责 HTTPS；管理后台不直接暴露 Spring Boot 端口。
- 收件人姓名、电话、地址只对有订单查看权限的角色返回完整内容。
- 日志不得记录密码、令牌、完整收件地址和完整 CSV 行。
- 配置密钥来自环境变量或未提交的本地配置，不写入镜像和 Git。

## 11. 错误处理与审计

### 11.1 错误格式

```json
{
  "code": "INVENTORY_INSUFFICIENT",
  "message": "可用库存不足",
  "fieldErrors": [],
  "traceId": "trace-id"
}
```

- 参数错误返回 400。
- 未认证返回 401。
- 无权限返回 403。
- 资源不存在返回 404。
- 业务状态冲突返回 409。
- 未预期异常返回 500，同时记录服务端日志。

### 11.2 审计

- 业务表记录创建人和更新人。
- 采购审核、库存调整、订单取消、发货和死信重放写入操作日志。
- 日志包含请求追踪 ID、用户 ID、资源、动作、结果和时间。
- 审计日志不保存密码、令牌和完整敏感个人信息。

## 12. 可观测性

- 后端统一生成或接收 `traceId`，写入日志和错误响应。
- Actuator 仅对内部网络开放健康检查、指标和基础运行信息。
- Docker Compose 为 API、PostgreSQL、Redis、RabbitMQ 和 Nginx 配置健康检查。
- RabbitMQ 管理端只对管理员或内部网络开放。
- 启动、消息消费失败、outbox 重试和库存事务异常必须产生明确日志。

## 13. 测试策略

### 13.1 后端

- 领域单元测试覆盖状态转换、数量计算和权限规则。
- 使用 Testcontainers 启动 PostgreSQL 和 RabbitMQ，禁止用 H2 替代 PostgreSQL 集成测试。
- 并发测试覆盖多个订单同时争抢同一库位库存。
- 集成测试覆盖采购收货、订单分配、取消和发货的完整事务。
- 集成测试覆盖 outbox 投递、消费者幂等和死信重试。
- ArchUnit 验证模块依赖边界。

### 13.2 前端

- Vitest 测试表单校验、状态映射和关键组合逻辑。
- Playwright 覆盖登录、采购收货、订单导入、拣货和发货关键流程。
- 对权限菜单和接口 401、403、409 状态进行验证。

### 13.3 验收与回归

- 测试用例与需求编号建立映射。
- 每条关键库存用例同时校验余额和库存流水。
- 后续迭代必须回归本迭代的采购入库、库存分配、取消和发货闭环。
- 人工检查移动端页面是否可用；首版主要面向桌面端。

## 14. 部署与运维

### 14.1 Docker Compose 服务

- `nginx`
- `web`
- `api`
- `postgres`
- `redis`
- `rabbitmq`

服务使用内部网络通信。对外只暴露 Nginx 端口；管理端和数据库端口默认不暴露到公网。

### 14.2 持久化卷

- PostgreSQL 数据
- RabbitMQ 数据和日志
- CSV 导入文件
- Nginx 证书和必要配置

### 14.3 启动与健康检查

- 所有服务配置健康检查。
- API 等待 PostgreSQL 健康后启动，并执行 Flyway 迁移。
- RabbitMQ 使用持久化队列和消息。
- 生产配置通过环境变量注入。

### 14.4 备份

- 每日执行 PostgreSQL 逻辑备份并保留最近备份。
- 默认保留最近 7 天备份，恢复步骤写入运维说明。
- CSV 导入文件和数据库备份位于不同文件，避免单一故障同时丢失。

## 15. 开发顺序

1. 初始化后端、前端、Docker Compose、Flyway 和基础质量命令。
2. 完成登录、用户、角色、权限和基础主数据。
3. 完成采购单、审核、收货、库存入库和流水。
4. 完成订单手工建单、库存分配、取消和库存占用。
5. 完成 CSV 异步导入、outbox 和 RabbitMQ 消费。
6. 完成拣货、复核、发货和库存扣减。
7. 完成前端页面、OpenAPI 类型生成和关键流程联调。
8. 完成自动化测试、回归测试和部署验证。

## 16. 技术决策记录

| 决策 | 结论 |
| --- | --- |
| 系统形态 | 模块化单体，不拆微服务 |
| 后端 | Java 21 + Spring Boot 3.5.x + MyBatis Plus |
| 前端 | Vue 3 + Vite + TypeScript + Vben Admin + Ant Design Vue |
| 数据库 | PostgreSQL |
| 认证授权 | Sa-Token |
| 异步消息 | RabbitMQ + outbox + 幂等消费 |
| 库存一致性 | PostgreSQL 本地事务、行锁、约束和只追加流水 |
| 前后端契约 | OpenAPI 生成前端类型和客户端 |
| 部署 | Docker Compose 单机部署 |
| 容量目标 | 1 万以内 SKU、每天 500 单以内 |

## 17. 变更记录

### 17.1 2026-12-20 追加：操作日志切面与单仓约束

对应需求：`FR-AUD-001 ~ 009`、`FR-MD-008`、`FR-MD-009`。原架构、模块边界和事务设计不变。

#### 17.1.1 数据表调整（V4 迁移）

在 `sys_operation_log` 上增量补列，不重建表：

| 列 | 说明 |
| --- | --- |
| `username` | 操作人账号快照，避免关联查询且用户改名后仍可追溯 |
| `resource_no` | 业务单号（如 `PO-20261220-0001`），可空 |
| `client_ip` | 请求来源 IP |

`detail` 继续使用 `jsonb`，存参数快照与错误码。新增 `(user_id, created_at desc)`、`(result, created_at desc)` 索引及 `resource_no` 部分索引。

单仓约束用部分唯一索引兜底：

```sql
create unique index uq_md_warehouse_active_per_org
    on md_warehouse (org_id)
    where status = 'ACTIVE';
```

#### 17.1.2 采集方式

- 声明式注解 `@Audited(resource, action, resourceNo)` 标注在 Controller 方法上，`resourceNo` 为可选 SpEL，可引用方法入参与返回结果（如 `#result.data.orderNo`）。
- 切面 `AuditAspect` 使用 `@Around` 环绕：先执行业务方法，成功写 `SUCCEEDED`，异常写 `FAILED` 后原样抛出，不改变原有异常处理链路。
- 操作人取 Sa-Token 会话（未登录时为系统账号 `anonymous`），追踪 ID 取 `TraceIdFilter` 写入的 MDC，IP 取 `RequestContextHolder`。
- SpEL 求值失败只降级为空单号，不影响主流程。

#### 17.1.3 事务与容错

- 日志写入使用 `TransactionTemplate` + `PROPAGATION_REQUIRES_NEW`，与业务事务解耦：
  - 业务回滚时失败日志已独立提交，保留现场。
  - 日志写入异常被捕获并降级为 `warn` 日志，绝不影响业务返回值。
- 明细快照通过 Jackson 转为 Map 后脱敏，键名命中 `password|token|phone|address|recipientName|secret` 的字段替换为 `***`，序列化结果截断到 4000 字符。
- 首版不做日志归档与自动清理，仅保留索引与查询能力，容量按每天 500 单估算可长期使用。

#### 17.1.4 查询与前端

- `GET /api/v1/operation-logs`：`keyword`、`resource`、`action`、`result`、`from`、`to`、`page`、`pageSize`，权限 `operation:audit`，按 `created_at desc, id desc` 排序。
- 前端新增 `AuditLogView`，路由 `/audit`，侧栏入口按 `operation:audit` 过滤；列表 + 组合筛选 + 明细抽屉（JSON 格式化展示）。

#### 17.1.5 单仓校验

- 应用层在创建/编辑仓库时统计同组织内其他启用仓库数量，命中即抛 `WAREHOUSE_ACTIVE_LIMIT`（409）。
- 数据库层由部分唯一索引兜底；`DataIntegrityViolationException` 按约束名区分，映射为同一业务错误码，避免误报为编码重复。
- `findFirstActiveWarehouseId` 语义在唯一索引生效后等价于“当前唯一启用仓库”，订单分配与采购收货逻辑不变。

#### 17.1.6 回归影响面

- 所有被 `@Audited` 标注的写接口：返回值、状态码、错误码必须与本迭代前一致。
- 采购、库存、订单、履约主流程事务行为不变（切面不参与事务边界）。
- 仓库状态变更相关：主数据页面、采购建单校验、订单分配取仓。

### 17.2 2026-12-20 追加：角色与权限维护

对应需求：`FR-AUTH-006 ~ 008`。不新增数据表，复用 `sys_role`、`sys_permission`、`sys_role_permission`。

#### 17.2.1 接口

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| `GET` | `/api/v1/roles/{code}/permissions` | 返回角色信息 + 全部权限点（含 `granted` 标记） |
| `PUT` | `/api/v1/roles/{code}/permissions` | 以请求体 `{"permissionCodes":[...]}` 整体替换该角色权限 |

两个接口均要求 `system:manage`；写接口加 `@Audited(resource="ROLE", action="UPDATE_PERMISSIONS", resourceNo="#code")`。

#### 17.2.2 实现要点

- 查询：一次取全部权限定义，再一次取该角色已授权编码，在应用层合并成 `granted` 视图，避免 N+1。
- 写入：事务内 `delete from sys_role_permission where role_id = ?` 后按编码逐条 `insert ... select id from sys_permission where code = ?`，天然校验外键。
- 校验顺序：角色存在且启用 → 编码均存在（否则 400 并列出未知编码）→ ADMIN 保护（否则 409）→ 落库。
- 去重与排序：入参 `distinct + sorted`，保证幂等。

#### 17.2.3 生效机制

现有实现没有权限缓存：`AuthPermissionProvider` 每次鉴权都通过 `AuthUserMapper.findPermissionCodes` 查库。因此保存后下一个请求即生效，无需清缓存或强制重新登录。若后续引入缓存，必须在本接口写入成功后按角色失效对应缓存，本条作为约束记录在此。

#### 17.2.4 前端

新增 `RolePermissionView`，路由 `/roles`，侧栏归入系统管理，按 `system:manage` 过滤。左侧角色列表，右侧按模块分组的权限勾选表；`ADMIN` 的 `system:manage` 勾选框禁用并给出说明；保存后重新拉取，未保存修改可重置。

#### 17.2.5 回归影响面

- 认证与权限判定：所有受保护接口的鉴权路径不变，仅配置来源被修改。
- 用户管理页：角色下拉仍走 `GET /api/v1/roles`，行为不变。
- 操作日志：新增 `ROLE/UPDATE_PERMISSIONS` 记录，日志页面筛选与展示需要能正常显示该资源。

### 17.3 2026-12-20 修订：资源化 RBAC

对应需求 `10.5`，取代 17.2 的单角色权限矩阵实现。

#### 17.3.1 表结构（V5 迁移）

| 变更 | 说明 |
| --- | --- |
| `sys_permission` → `sys_resource` | 新增 `name`、`type`（MENU/ACTION）、`parent_code`、`route_path`、`sort_no` |
| `sys_role_permission` → `sys_role_resource` | 列 `permission_id` 改为 `resource_id`，语义变为角色↔资源 |
| 数据补种 | 8 个菜单资源 + 17 个操作资源（原权限码），操作通过 `parent_code` 挂到菜单 |
| 角色中文化 | `PURCHASER` → 采购员，`WAREHOUSE_OPERATOR` → 仓库操作员 |
| 默认授权 | 三个默认角色补挂各自可见菜单 |

菜单资源与路由：`menu:masterdata`、`menu:procurement`、`menu:inventory`、`menu:orders`、`menu:fulfillment`、`menu:system`、`menu:audit`、`menu:roles`。前端路由与侧栏改为按菜单资源码守卫，接口仍用操作码校验。

#### 17.3.2 接口

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| `GET` | `/api/v1/resources` | 资源清单（只读，含类型、父级、路由） |
| `GET` | `/api/v1/roles` | 角色列表，附用户数与资源数 |
| `POST` | `/api/v1/roles` | 新建角色（编码唯一） |
| `PUT` | `/api/v1/roles/{code}` | 重命名角色 |
| `DELETE` | `/api/v1/roles/{code}` | 删除角色（内置与占用保护） |
| `GET` | `/api/v1/roles/{code}/resources` | 角色资源与授予状态 |
| `PUT` | `/api/v1/roles/{code}/resources` | 整体替换角色资源 |

全部要求 `system:manage`；写接口分别记录 `ROLE/CREATE`、`ROLE/RENAME`、`ROLE/DELETE`、`ROLE/UPDATE_PERMISSIONS` 审计日志。

#### 17.3.3 角色删除与保护

- `ADMIN` 不可删除（`ROLE_BUILTIN_PROTECTED`）。
- 仍被 `sys_user_role` 引用的角色不可删除（`ROLE_IN_USE`），需先把用户改到其他角色。
- 删除时先清理 `sys_role_resource` 再删 `sys_role`，整个过程在一个事务内。

#### 17.3.4 前端

单页三页签：

1. 角色：表格展示角色、编码、用户数、资源数，支持新建、重命名、删除。
2. 资源：只读树形清单，展示菜单及其下属操作、编码、类型与路由。
3. 权限：选择角色后按菜单分组勾选资源，勾选菜单联动其下操作；`ADMIN` 的 `system:manage` 锁定。

#### 17.3.5 回归影响面

- 所有路由与侧栏守卫从操作码改为菜单码，需回归各角色的可见菜单。
- 鉴权链路的 SQL 由 `sys_permission` 改为 `sys_resource`，认证与 403 行为需回归。
- 用户管理页角色下拉复用了新的 `GET /roles`，字段扩展但 `code`/`name` 不变。
