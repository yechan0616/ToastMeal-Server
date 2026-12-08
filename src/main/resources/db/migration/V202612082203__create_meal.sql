create table meal
(
    id         uuid primary key,
    school_id  uuid          not null,
    served_on  date          not null,
    type       varchar(10)   not null,
    dishes     jsonb         not null,
    raw_menu   text          not null,
    calories   numeric(6, 1),
    nutrition  jsonb         not null,
    origin     jsonb         not null,
    created_at timestamptz   not null,
    updated_at timestamptz   not null,
    constraint meal_school_fk foreign key (school_id) references school (id) on delete restrict,
    constraint meal_slot_key unique (school_id, served_on, type),
    constraint meal_type_check check (type in ('BREAKFAST', 'LUNCH', 'DINNER')),
    constraint meal_dishes_check check (jsonb_typeof(dishes) = 'array'),
    constraint meal_calories_check check (calories is null or calories >= 0)
);

create table meal_fetch
(
    id         uuid primary key,
    school_id  uuid        not null,
    week_start date        not null,
    fetched_at timestamptz not null,
    created_at timestamptz not null,
    updated_at timestamptz not null,
    constraint meal_fetch_school_fk foreign key (school_id) references school (id) on delete cascade,
    constraint meal_fetch_week_key unique (school_id, week_start),
    constraint meal_fetch_monday_check check (extract(isodow from week_start) = 1)
);
