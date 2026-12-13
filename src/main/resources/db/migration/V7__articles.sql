create table article (
    id uuid primary key,
    author_id uuid not null,
    title varchar(255) not null,
    body text not null,
    category varchar(255) not null,
    cover_key varchar(64),
    status varchar(16) not null,
    created_at timestamp(6) with time zone not null,
    published_at timestamp(6) with time zone,
    updated_at timestamp(6) with time zone not null
);
create index article_author_idx on article(author_id);
create index article_status_published_idx on article(status, published_at desc);
