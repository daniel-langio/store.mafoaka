-- new uuid for every row
alter table app_user add column nid uuid not null default gen_random_uuid();
alter table product add column nid uuid not null default gen_random_uuid();
alter table featured_filter add column nid uuid not null default gen_random_uuid();
alter table cart_item add column nid uuid not null default gen_random_uuid();
alter table favorite add column nid uuid not null default gen_random_uuid();
alter table orders add column nid uuid not null default gen_random_uuid();
alter table product_image add column nid uuid not null default gen_random_uuid();
-- references
alter table product add column nowner uuid;
update product t set nowner = u.nid from app_user u where t.owner_id = u.id;
alter table cart_item add column nuser uuid, add column nprod uuid;
update cart_item t set nuser = u.nid from app_user u where t.user_id = u.id;
update cart_item t set nprod = p.nid from product p where t.product_id = p.id;
alter table favorite add column nuser uuid, add column nprod uuid;
update favorite t set nuser = u.nid from app_user u where t.user_id = u.id;
update favorite t set nprod = p.nid from product p where t.product_id = p.id;
alter table orders add column nuser uuid;
update orders t set nuser = u.nid from app_user u where t.user_id = u.id;
alter table product_image add column nprod uuid;
update product_image t set nprod = p.nid from product p where t.product_id = p.id;
alter table site_settings add column nhero uuid;
update site_settings t set nhero = p.nid from product p where t.hero_product_id = p.id;
-- swap columns
alter table product drop column owner_id; alter table product rename column nowner to owner_id;
alter table cart_item drop column user_id, drop column product_id;
alter table cart_item rename column nuser to user_id; alter table cart_item rename column nprod to product_id;
alter table favorite drop column user_id, drop column product_id;
alter table favorite rename column nuser to user_id; alter table favorite rename column nprod to product_id;
alter table orders drop column user_id; alter table orders rename column nuser to user_id;
alter table product_image drop column product_id; alter table product_image rename column nprod to product_id;
alter table site_settings drop column hero_product_id; alter table site_settings rename column nhero to hero_product_id;
-- primary keys
do $$ declare t text; begin
 foreach t in array array['app_user','product','featured_filter','cart_item','favorite','orders','product_image'] loop
  execute format('alter table %I drop column id cascade', t);
  execute format('alter table %I rename column nid to id', t);
  execute format('alter table %I alter column id drop default', t);
  execute format('alter table %I add primary key (id)', t);
 end loop; end $$;
