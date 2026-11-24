alter table orders
    add column status varchar(16) not null default 'PENDING',
    add column amount_mga bigint,
    add column notification_token varchar(64),
    add column pay_url text;
