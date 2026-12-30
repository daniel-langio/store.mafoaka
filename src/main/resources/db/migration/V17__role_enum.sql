alter table app_user drop constraint app_user_role_check;
create type role as enum ('USER', 'ADMIN');
alter table app_user alter column role type role using role::role;
comment on type role is 'USER buys and sells; ADMIN acts on any account.';
