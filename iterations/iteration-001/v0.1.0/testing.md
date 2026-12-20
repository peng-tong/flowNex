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

### 2.5 操作日志与单仓约束（2026-12-20 追加）

| 用例编号 | 对应需求 | 测试内容 | 预期结果 | 状态 |
| --- | --- | --- | --- | --- |
| AUD-T-001 | FR-AUD-001/002 | 管理员登录后查询操作日志 | 出现 `AUTH/LOGIN/SUCCEEDED`，含操作人、用户 ID、业务单号为空、traceId | 通过 |
| AUD-T-002 | FR-AUD-003/005 | 使用错误密码登录 | 写入 `FAILED` 记录，detail 中 `errorCode=AUTH_INVALID_CREDENTIALS`，密码为 `***` | 通过 |
| AUD-T-003 | FR-AUD-003 | 审核不存在的采购单 | 接口 404，日志写入 `PURCHASE_ORDER/APPROVE/FAILED` 与错误码，采购单数量不变 | 通过 |
| AUD-T-004 | FR-AUD-004 | 业务异常回滚后检查日志表 | 失败日志已独立提交，业务事务未留下脏数据 | 通过 |
| AUD-T-005 | FR-AUD-007 | 按资源、结果、关键字、时间范围查询 | 分页返回且按时间倒序 | 通过 |
| AUD-T-006 | FR-AUD-008 | 采购员访问操作日志接口 | 返回 403，侧栏不出现入口 | 通过 |
| AUD-T-007 | FR-AUD-009 | 打开操作日志页面并查看明细 | 列表展示成功/失败记录，抽屉展示格式化 JSON | 通过 |
| MD-T-010 | FR-MD-008/009 | 已存在启用仓库时再创建启用仓库 | 409 `WAREHOUSE_ACTIVE_LIMIT` | 通过 |
| MD-T-011 | FR-MD-008 | 将停用仓库编辑为启用 | 409 `WAREHOUSE_ACTIVE_LIMIT` | 通过 |
| MD-T-012 | FR-MD-009 | 数据库层部分唯一索引 | 绕过应用层直接插入第二个 ACTIVE 仓库被数据库拒绝 | 通过 |

### 2.6 角色与权限维护（2026-12-20 追加）

| 用例编号 | 对应需求 | 测试内容 | 预期结果 | 状态 |
| --- | --- | --- | --- | --- |
| RBAC-T-001 | FR-AUTH-006/009 | 查询资源清单 | 返回 25 项：8 个菜单 + 17 个操作，含类型、父级与路由 | 通过 |
| RBAC-T-002 | FR-AUTH-006/010 | 查询角色列表 | 3 个默认角色，`PURCHASER`=采购员、`WAREHOUSE_OPERATOR`=仓库操作员，附用户数与资源数 | 通过 |
| RBAC-T-003 | FR-AUTH-008 | 给采购员追加「库存管理」菜单与 `inventory:view` 后用同一令牌访问库存接口 | 立即 200，`/auth/me` 含 `menu:inventory` | 通过 |
| RBAC-T-004 | FR-AUTH-008 | 取消采购员 `purchase:view` 后访问采购列表 | 立即 403 | 通过 |
| RBAC-T-005 | FR-AUTH-008 | 保存角色资源 | 写入 `ROLE/UPDATE_PERMISSIONS` 日志，业务单号为角色编码 | 通过 |
| RBAC-T-006 | FR-AUTH-010 | 新建角色、重命名、授权、删除 | 全流程成功；重复编码 409 | 通过 |
| RBAC-T-007 | FR-AUTH-010 | 删除仍有用户的角色、删除 ADMIN | 分别 409 `ROLE_IN_USE`、`ROLE_BUILTIN_PROTECTED` | 通过 |
| RBAC-T-008 | FR-AUTH-008/011 | 移除 ADMIN 的 `system:manage`、提交未知资源、非法角色编码 | 409 `ROLE_PERMISSION_PROTECTED`、400 `RESOURCE_UNKNOWN`、400 参数校验 | 通过 |
| RBAC-T-009 | FR-AUTH-007 | 采购员访问资源清单、角色资源、新建角色 | 均返回 403，侧栏无入口 | 通过 |
| RBAC-T-010 | FR-AUTH-008 | 权限页勾选交互 | 三个角色勾选数分别为 25 / 6 / 10，勾选菜单联动子项，修改后“保存授权”由禁用变为可用 | 通过 |

## 3. 自动化测试结果

后端全量测试：

```powershell
docker run --rm --network host `
  -v /var/run/docker.sock:/var/run/docker.sock `
  -v /opt/flownex-work/apps/backend:/src -w /src `
  maven:3.9.10-eclipse-temurin-21 `
  mvn -B -ntp -s maven-settings.xml test
```

```text
Tests run: 49, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

测试执行方式：Maven 容器挂载宿主机 Docker Socket，Testcontainers 直接使用远程服务器 Docker 26.1.3 拉起 PostgreSQL 17、Redis 7.4、RabbitMQ 4。Ryuk 关闭，测试容器由 Testcontainers 在用例结束时自行停止。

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

本迭代追加的 `OperationAuditFlowTest`：

```text
Tests run: 4, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

覆盖内容：

- 登录成功写入 `AUTH/LOGIN/SUCCEEDED`，带 userId、用户名、traceId。
- 登录失败写入 `FAILED` 并记录 `errorCode=AUTH_INVALID_CREDENTIALS`，密码字段被替换为 `***`。
- 审核不存在的采购单写入 `FAILED` 并记录 `PURCHASE_ORDER_NOT_FOUND`，业务数据未变更。
- 操作日志查询接口分页可用，采购员访问返回 403。
- 同组织第二个启用仓库在创建与编辑两条路径上均被拒绝，库中 ACTIVE 仓库保持 1 条。

本迭代追加的 `RbacFlowTest`：

```text
Tests run: 5, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

覆盖内容：

- 资源清单返回 25 项，菜单与操作为父子结构；默认角色名称已中文化。
- 授予菜单与操作后同一会话立即放行，撤销操作后立即 403。
- 角色新建、重命名、授权、删除全流程，重复编码 `ROLE_CODE_EXISTS`。
- 删除占用角色 `ROLE_IN_USE`、删除 ADMIN `ROLE_BUILTIN_PROTECTED`、移除 `system:manage` `ROLE_PERMISSION_PROTECTED`。
- 未知资源 `RESOURCE_UNKNOWN`，非法角色编码 400，采购员访问 403。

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
| REG-014 | 采购、库存、订单、履约写接口在加入审计切面后返回值与错误码不变 | 通过 |
| REG-015 | 业务事务回滚时失败日志仍落库，业务数据不残留 | 通过 |
| REG-016 | 登录、退出、会话恢复、停用用户失效等认证行为不变 | 通过 |
| REG-017 | 用户管理创建/编辑与角色分配行为不变 | 通过 |
| REG-018 | 仓库启用状态相关的采购建单、订单分配取仓逻辑不变 | 通过 |
| REG-019 | 资源化 RBAC 后，认证、会话恢复与菜单过滤仍按最新配置生效 | 通过 |
| REG-020 | 用户管理页角色下拉复用的 `GET /api/v1/roles` 字段扩展后仍可用 | 通过 |
| REG-021 | 操作日志新增 `ROLE` 资源后，查询接口与页面筛选正常 | 通过 |
| REG-022 | V5 迁移后原有 40 余项业务接口鉴权行为不变（采购/库存/订单/履约） | 通过 |
| REG-023 | 侧栏与工作台入口按菜单资源码过滤，默认三角色可见菜单与本迭代前一致 | 通过 |
| REG-024 | 前端 Ant Design 组件注册完整性（复选框、弹窗、日期范围、开关等） | 通过 |

## 5. 运行验证

系统地址：

```text
http://123.56.56.97/
```

管理员账号：`admin`，密码存放于服务器 `/opt/flownex/apps/.env`（不入库、不写入本文档）。

部署目录：`/opt/flownex`，编排文件 `apps/compose.yml` + `apps/compose.remote.yml`（Web 发布 80，API 与 RabbitMQ 管理台仅监听 `127.0.0.1`）。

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

公网验证：`/` 200、`/healthz` 200、`/api/v1/system/ping` 返回 `UP`、未带令牌访问业务接口返回 401、管理员登录后可读取业务列表与操作日志。

数据库当前保持干净初始状态，仅包含引导管理员账号，outbox 无积压；操作日志随真实操作持续累积。

## 6. 已知限制与待确认项

- 首版不接真实淘宝、京东、抖店、Shopify 等平台，CSV 和模拟渠道是平台数据入口。
- 不包含退货、售后、物流轨迹、多仓调拨、财务和平台 Webhook。
- RabbitMQ 死信管理、人工重试和重放页面未纳入本迭代。
- 操作日志只覆盖写操作（登录、主数据、用户、采购、库存调整、订单、履约），不记录查询类请求。
- 操作日志首版不提供归档与自动清理策略，按每天 500 单估算可长期保留；明细超过 4000 字符会被截断。
- 审计写库失败时降级为 `warn` 日志，不阻塞业务；该场景通过单元日志而非用例覆盖。
- 测试套件在 `@DirtiesContext` 关闭上下文时，定时 outbox 任务会打印一次连接已关闭的告警，属测试期噪声，不影响用例结果。
- 测试文档等待用户确认；用户确认后本迭代才按完成标准收尾。
