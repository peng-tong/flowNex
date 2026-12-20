# FlowNex Canvas UI Prototype

基于“画布”方向制作的完整前端原型，页面结构、字段、状态和操作入口与当前系统保持一致。

## 页面

- `#dashboard` 运营工作台
- `#master-data` 主数据
- `#procurement` 采购管理
- `#inventory` 库存管理
- `#orders` 订单管理
- `#fulfillment` 履约管理
- `#system` 用户与角色
- `#audit` 操作日志
- `#roles` 角色与权限
- `#login` 登录

侧栏默认展开，可通过顶部按钮在完整菜单与图标栏之间切换，并会记住上次状态。

## 本地查看

在 `apps/web` 运行 `pnpm dev` 后访问：

```text
http://localhost:5173/canvas-system/index.html#dashboard
```
