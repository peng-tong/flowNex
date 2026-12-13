insert into md_org (code, name, status)
values ('DEFAULT', 'FlowNex', 'ACTIVE')
on conflict (code) do nothing;

create sequence if not exists doc_number_seq start with 1000 increment by 1;
