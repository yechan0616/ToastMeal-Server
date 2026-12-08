-- Local profile only. Every row is idempotent so the script can rerun when it changes.

-- synced_at in 1970 so the startup sync still fetches every other school.
insert into school (id, neis_code, office_code, name, kind, region, address, synced_at, created_at, updated_at)
values ('01a25600-0000-7000-8000-000000000001', '7140161', 'Q10', '나주고등학교', 'HIGH',
        '전남광주통합특별시(전남)', '전남광주통합특별시 나주시 나주천2길 26', '1970-01-01T00:00:00Z', now(), now())
on conflict (neis_code) do nothing;

insert into app_user (id, email, password_hash, nickname, school_id, failed_sign_ins, created_at, updated_at)
values ('01a25600-0000-7000-8000-000000000101', 'haneul@example.com', '{argon2}$argon2id$v=19$m=16384,t=2,p=1$DGBFcqG/4neZlqzEpqfjQg$dg9MbqUT8G5ID6P2qv+aKrQ25SN0xRj+igNJdg3mi2w', '하늘',
        (select id from school where neis_code = '7140161'), 0, now(), now()),
       ('01a25600-0000-7000-8000-000000000102', 'bada@example.com', '{argon2}$argon2id$v=19$m=16384,t=2,p=1$DGBFcqG/4neZlqzEpqfjQg$dg9MbqUT8G5ID6P2qv+aKrQ25SN0xRj+igNJdg3mi2w', '바다',
        (select id from school where neis_code = '7140161'), 0, now(), now())
on conflict (email) do nothing;

insert into post (id, school_id, author_id, title, content, view_count, created_at, updated_at)
select v.id::uuid, s.id, u.id, v.title, v.content, 0, now() - v.age::interval, now() - v.age::interval
from (values ('01a25600-0000-7000-8000-000000000201', 'haneul@example.com', '오늘 석식 라면 나온 거 실화?',
              '대파계란라면에 밥버거까지. 석식 신청 안 한 사람 아쉽겠다', '2 hours'),
             ('01a25600-0000-7000-8000-000000000202', 'bada@example.com', '급식 별점 다들 몇 점 줬어?',
              '나는 오늘 중식 4점. 캠핑모듬구이 양이 좀 적었음', '1 day'))
         as v(id, email, title, content, age)
         join app_user u on u.email = v.email
         join school s on s.neis_code = '7140161'
on conflict (id) do nothing;

insert into comment (id, post_id, author_id, content, created_at, updated_at)
select v.id::uuid, v.post_id::uuid, u.id, v.content, now() - v.age::interval, now() - v.age::interval
from (values ('01a25600-0000-7000-8000-000000000301', '01a25600-0000-7000-8000-000000000201', 'bada@example.com',
              '피자볼도 있었어 ㅋㅋ', '1 hour'),
             ('01a25600-0000-7000-8000-000000000302', '01a25600-0000-7000-8000-000000000202', 'haneul@example.com',
              '나는 5점! 꼬김떡 맛있었음', '20 hours'))
         as v(id, post_id, email, content, age)
         join app_user u on u.email = v.email
where exists (select 1 from post p where p.id = v.post_id::uuid)
on conflict (id) do nothing;
