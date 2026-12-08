create extension if not exists pg_trgm;

create table school
(
    id          uuid primary key,
    neis_code   varchar(10)  not null,
    office_code varchar(10)  not null,
    name        varchar(100) not null,
    kind        varchar(20)  not null,
    region      varchar(30)  not null,
    address     varchar(300),
    synced_at   timestamptz  not null,
    created_at  timestamptz  not null,
    updated_at  timestamptz  not null,
    constraint school_neis_code_key unique (neis_code),
    constraint school_neis_code_check check (length(btrim(neis_code)) > 0),
    constraint school_name_check check (length(btrim(name)) > 0),
    constraint school_kind_check check (kind in ('ELEMENTARY', 'MIDDLE', 'HIGH', 'SPECIAL', 'OTHER'))
);

create index school_name_trgm_idx on school using gin (name gin_trgm_ops);
