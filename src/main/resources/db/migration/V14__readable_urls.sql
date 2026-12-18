alter table app_user add column handle varchar(30);
create unique index app_user_handle_key on app_user (handle);
alter table product add column slug varchar(80);
create unique index product_owner_slug_key on product (owner_id, slug);
