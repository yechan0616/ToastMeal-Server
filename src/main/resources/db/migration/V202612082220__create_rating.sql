create table rating
(
    id         uuid primary key,
    user_id    uuid        not null,
    meal_id    uuid        not null,
    score      integer     not null,
    created_at timestamptz not null,
    updated_at timestamptz not null,
    constraint rating_user_fk foreign key (user_id) references app_user (id) on delete cascade,
    constraint rating_meal_fk foreign key (meal_id) references meal (id) on delete restrict,
    constraint rating_user_meal_key unique (user_id, meal_id),
    constraint rating_score_check check (score between 1 and 5)
);

create index rating_meal_id_idx on rating (meal_id);
