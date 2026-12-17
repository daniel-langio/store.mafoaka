create table api_key (
    id uuid primary key,
    user_id uuid not null,
    name varchar(255) not null,
    hash varchar(64) not null unique,
    hint varchar(16) not null,
    created_at timestamp(6) with time zone not null,
    revoked_at timestamp(6) with time zone
);
create index api_key_user_idx on api_key(user_id);
