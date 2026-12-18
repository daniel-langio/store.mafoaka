alter table product_image add column external_url varchar(2048);
alter table product_image alter column image_key drop not null;
alter table product add column cover_url varchar(2048);
