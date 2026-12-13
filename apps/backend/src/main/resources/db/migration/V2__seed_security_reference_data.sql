insert into sys_permission (code, description)
values
    ('system:manage', 'Manage users, roles, and system configuration'),
    ('masterdata:manage', 'Manage warehouses, locations, products, and SKUs'),
    ('supplier:manage', 'Manage suppliers'),
    ('purchase:view', 'View purchase orders'),
    ('purchase:create', 'Create purchase orders'),
    ('purchase:submit', 'Submit purchase orders'),
    ('purchase:approve', 'Approve or reject purchase orders'),
    ('purchase:receive', 'Receive approved purchase orders'),
    ('inventory:view', 'View inventory and inventory ledger'),
    ('inventory:adjust', 'Post inventory adjustments'),
    ('order:view', 'View orders'),
    ('order:create', 'Create orders'),
    ('order:cancel', 'Cancel orders before picking'),
    ('order:allocate', 'Allocate inventory to orders'),
    ('fulfillment:pick', 'Pick and review orders'),
    ('fulfillment:ship', 'Ship orders'),
    ('operation:audit', 'View operational audit data')
on conflict (code) do nothing;

insert into sys_role (code, name)
values
    ('ADMIN', 'Administrator'),
    ('PURCHASER', 'Purchaser'),
    ('WAREHOUSE_OPERATOR', 'Warehouse operator')
on conflict (code) do nothing;

insert into sys_role_permission (role_id, permission_id)
select role.id, permission.id
from sys_role role
cross join sys_permission permission
where role.code = 'ADMIN'
on conflict do nothing;

insert into sys_role_permission (role_id, permission_id)
select role.id, permission.id
from sys_role role
join sys_permission permission
    on permission.code in (
        'supplier:manage',
        'purchase:view',
        'purchase:create',
        'purchase:submit'
    )
where role.code = 'PURCHASER'
on conflict do nothing;

insert into sys_role_permission (role_id, permission_id)
select role.id, permission.id
from sys_role role
join sys_permission permission
    on permission.code in (
        'purchase:view',
        'purchase:receive',
        'inventory:view',
        'order:view',
        'fulfillment:pick',
        'fulfillment:ship'
    )
where role.code = 'WAREHOUSE_OPERATOR'
on conflict do nothing;
