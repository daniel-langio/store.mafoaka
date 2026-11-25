alter table product add column file_key varchar(64), add column file_name varchar(255);
create table download (
    id uuid primary key,
    token varchar(64) not null unique,
    order_id uuid not null,
    product_name varchar(255),
    file_key varchar(64) not null,
    file_name varchar(255) not null,
    expires_at timestamp(6) with time zone, -- null until the order is paid
    used boolean not null default false
);
create index download_order_idx on download(order_id);
