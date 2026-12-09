create table email_code
(
    id              uuid primary key,
    email           varchar(320) not null,
    purpose         varchar(20)  not null,
    code_hash       bytea        not null,
    failed_attempts integer      not null,
    sent_at         timestamptz  not null,
    expires_at      timestamptz  not null,
    created_at      timestamptz  not null,
    updated_at      timestamptz  not null,
    constraint email_code_email_purpose_key unique (email, purpose),
    constraint email_code_purpose_check check (purpose in ('SIGN_UP', 'RESET_PASSWORD')),
    constraint email_code_code_hash_check check (octet_length(code_hash) = 32),
    constraint email_code_failed_attempts_check check (failed_attempts >= 0)
);

create index email_code_expires_at_idx on email_code (expires_at);
