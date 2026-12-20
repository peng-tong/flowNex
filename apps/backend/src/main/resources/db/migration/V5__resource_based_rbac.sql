-- 资源模型：sys_permission 升级为 sys_resource，区分菜单与操作两类资源
alter table sys_permission rename to sys_resource;

alter table sys_resource
    add column name varchar(100),
    add column type varchar(20) not null default 'ACTION',
    add column parent_code varchar(100),
    add column route_path varchar(200),
    add column sort_no int not null default 900;

update sys_resource set name = description;
alter table sys_resource alter column name set not null;

alter table sys_resource
    add constraint ck_sys_resource_type check (type in ('MENU', 'ACTION'));

create index idx_sys_resource_parent on sys_resource (parent_code, sort_no);

insert into sys_resource (code, name, description, type, parent_code, route_path, sort_no)
values
    ('menu:masterdata', '主数据', '仓库、库位、商品、SKU 与供应商', 'MENU', null, '/master-data', 20),
    ('menu:procurement', '采购管理', '采购单、审核、收货与上架', 'MENU', null, '/procurement', 30),
    ('menu:inventory', '库存管理', '库存余额、流水与盘点调整', 'MENU', null, '/inventory', 40),
    ('menu:orders', '订单管理', '手工建单、导入、分配与取消', 'MENU', null, '/orders', 50),
    ('menu:fulfillment', '履约管理', '拣货、复核与发货', 'MENU', null, '/fulfillment', 60),
    ('menu:system', '用户管理', '后台账号与角色分配', 'MENU', null, '/system', 70),
    ('menu:audit', '操作日志', '关键操作留痕与查询', 'MENU', null, '/audit', 80),
    ('menu:roles', '角色与权限', '角色维护与资源授权', 'MENU', null, '/roles', 90)
on conflict (code) do nothing;

update sys_resource set parent_code = 'menu:masterdata'
 where code in ('masterdata:manage', 'supplier:manage');
update sys_resource set parent_code = 'menu:procurement'
 where code in ('purchase:view', 'purchase:create', 'purchase:submit',
                'purchase:approve', 'purchase:receive');
update sys_resource set parent_code = 'menu:inventory'
 where code in ('inventory:view', 'inventory:adjust');
update sys_resource set parent_code = 'menu:orders'
 where code in ('order:view', 'order:create', 'order:allocate', 'order:cancel');
update sys_resource set parent_code = 'menu:fulfillment'
 where code in ('fulfillment:pick', 'fulfillment:ship');
update sys_resource set parent_code = 'menu:system' where code = 'system:manage';
update sys_resource set parent_code = 'menu:audit' where code = 'operation:audit';

-- 角色与资源关联表
alter table sys_role_permission rename to sys_role_resource;
alter table sys_role_resource rename column permission_id to resource_id;

-- 默认角色补挂菜单资源：菜单控制入口可见性，操作码继续控制接口
insert into sys_role_resource (role_id, resource_id)
select role.id, resource.id
  from sys_role role
  cross join sys_resource resource
 where role.code = 'ADMIN'
   and resource.type = 'MENU'
on conflict do nothing;

insert into sys_role_resource (role_id, resource_id)
select role.id, resource.id
  from sys_role role
  join sys_resource resource
    on resource.code in ('menu:masterdata', 'menu:procurement')
 where role.code = 'PURCHASER'
on conflict do nothing;

insert into sys_role_resource (role_id, resource_id)
select role.id, resource.id
  from sys_role role
  join sys_resource resource
    on resource.code in ('menu:procurement', 'menu:inventory',
                         'menu:orders', 'menu:fulfillment')
 where role.code = 'WAREHOUSE_OPERATOR'
on conflict do nothing;

-- 默认角色中文化
update sys_role set name = '采购员' where code = 'PURCHASER';
update sys_role set name = '仓库操作员' where code = 'WAREHOUSE_OPERATOR';
