alter table sys_operation_log
    add column username varchar(64),
    add column resource_no varchar(100),
    add column client_ip varchar(64);

create index idx_sys_operation_log_user_created
    on sys_operation_log (user_id, created_at desc);

create index idx_sys_operation_log_result_created
    on sys_operation_log (result, created_at desc);

create index idx_sys_operation_log_resource_no
    on sys_operation_log (resource_no)
    where resource_no is not null;

create unique index uq_md_warehouse_active_per_org
    on md_warehouse (org_id)
    where status = 'ACTIVE';
