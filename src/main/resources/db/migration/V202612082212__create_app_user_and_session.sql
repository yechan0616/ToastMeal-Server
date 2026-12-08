create table app_user
(
    id              uuid primary key,
    email           varchar(320) not null,
    password_hash   varchar(255) not null,
    nickname        varchar(20)  not null,
    school_id       uuid,
    failed_sign_ins integer      not null,
    locked_until    timestamptz,
    created_at      timestamptz  not null,
    updated_at      timestamptz  not null,
    constraint app_user_email_key unique (email),
    constraint app_user_email_check check (email = lower(email) and position('@' in email) > 1),
    constraint app_user_nickname_check check (length(btrim(nickname)) between 1 and 20),
    constraint app_user_failed_sign_ins_check check (failed_sign_ins >= 0),
    constraint app_user_school_fk foreign key (school_id) references school (id) on delete set null
);

create index app_user_school_id_idx on app_user (school_id);

create table user_session
(
    id           uuid primary key,
    user_id      uuid        not null,
    token_hash   bytea       not null,
    last_used_at timestamptz not null,
    expires_at   timestamptz not null,
    created_at   timestamptz not null,
    updated_at   timestamptz not null,
    constraint user_session_user_fk foreign key (user_id) references app_user (id) on delete cascade,
    constraint user_session_token_hash_key unique (token_hash),
    constraint user_session_token_hash_check check (octet_length(token_hash) = 32)
);

create index user_session_user_id_idx on user_session (user_id);
create index user_session_expires_at_idx on user_session (expires_at);
