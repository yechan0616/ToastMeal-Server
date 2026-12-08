create table post
(
    id            uuid primary key,
    school_id     uuid          not null,
    author_id     uuid          not null,
    title         varchar(60)   not null,
    content       varchar(2000) not null,
    view_count    integer       not null,
    created_at    timestamptz   not null,
    updated_at    timestamptz   not null,
    constraint post_school_fk foreign key (school_id) references school (id) on delete restrict,
    constraint post_author_fk foreign key (author_id) references app_user (id) on delete cascade,
    constraint post_title_check check (length(btrim(title)) > 0),
    constraint post_content_check check (length(btrim(content)) > 0),
    constraint post_view_count_check check (view_count >= 0)
);

create index post_school_created_idx on post (school_id, created_at desc, id desc);
create index post_author_id_idx on post (author_id);

create table comment
(
    id         uuid primary key,
    post_id    uuid         not null,
    author_id  uuid         not null,
    content    varchar(500) not null,
    created_at timestamptz  not null,
    updated_at timestamptz  not null,
    constraint comment_post_fk foreign key (post_id) references post (id) on delete cascade,
    constraint comment_author_fk foreign key (author_id) references app_user (id) on delete cascade,
    constraint comment_content_check check (length(btrim(content)) > 0)
);

create index comment_post_created_idx on comment (post_id, created_at, id);
create index comment_author_id_idx on comment (author_id);
