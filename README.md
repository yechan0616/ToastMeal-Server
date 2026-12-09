# ToastMeal-server

[English](#english) | [한국어](#korean)

<a id="english"></a>

## English

The API server for ToastMeal, a school meal app. The mobile app lives in [ToastMeal-client](https://github.com/yechan0616/ToastMeal-client).

### Tech stack

| | |
| --- | --- |
| Language / framework | Kotlin 2.3, Spring Boot 4.1, Java 25 |
| Data | PostgreSQL 18 (pg_trgm, jsonb), Spring Data JPA, JdbcTemplate, Flyway |
| External APIs | NEIS Open API (schools, meals), Google Gemini (tray images) |
| Security | Spring Security (Bearer tokens), Argon2id |
| Docs | springdoc-openapi (`public` / `app` groups) |
| Quality | JUnit 5, Testcontainers, ArchUnit, ktlint (Spotless), MockRestServiceServer |

### Architecture

```
app.yechan.meal
├── domain/
│   ├── school   school search, NEIS school sync
│   ├── meal     meal lookup, NEIS fetch and cache, menu parsing
│   ├── auth     sign-up (email code), login, sessions, password change/reset, account deletion
│   ├── user     profile, nickname, my school
│   ├── rating   meal ratings
│   ├── tray     AI tray image (Gemini)
│   └── post     school board posts and comments
└── global/      security, error handling (Problem Details), NEIS client, time (Asia/Seoul)
```

Each domain depends in one direction only: `controller → service → repository / entity`. ArchUnit tests enforce that `global` does not know `domain`, controllers never touch repositories or entities, other domains are reached only through services and DTOs, and there are no cycles between domains.

| API | Auth | Purpose |
| --- | --- | --- |
| `/api/v1/public/**` | None | School search, meals, rating stats |
| `/api/v1/auth/**` | None / session | Email codes, sign-up, login, password reset, logout |
| `/api/v1/me/**` | Session | Profile, school, password, account deletion, ratings, AI tray image |
| `/api/v1/schools/{id}/posts`, `/api/v1/posts/**`, `/api/v1/comments/**` | Session | School board |

### Implementation notes

- **Meal cache** — Fetches are tracked per school × week (Monday start, KST). Past weeks are fetched once; the current and future weeks are refetched after 6 hours, and multiple weeks share one NEIS call. Meal ids stay stable across refetches so ratings are kept, and stored meals are served when NEIS fails.
- **Menu parsing** — Formats were checked against 1,418 real meals from 57 schools. Dishes are split on `<br/>`, only a trailing `(1.2.5.6)` is read as allergens (`(1/4)` or `(5,6선택)` inside a name stay as-is), and marker symbols (`* - @`) are stripped. Real responses are used as test fixtures.
- **School sync** — Monthly, and on startup if the last sync is older than 31 days, schools are upserted in batches of 1,000, skipping rows with blank or duplicate school codes.
- **NEIS key protection** — NEIS takes the key in the query string, so exception messages carrying the request URL are kept out of logs and exception causes.
- **Login** — Argon2id passwords; 15-minute lock after 5 failures (failures are saved even when the request ends in an exception); a dummy hash is compared for unknown emails so timing is the same. Sessions are opaque `tm_` tokens stored only as SHA-256, and changing the password signs out other devices.
- **Email codes** — 6-digit codes for sign-up and password reset: hash only, valid 30 minutes, discarded after 5 wrong tries, resend once per 30 seconds. Reset answers the same for unknown emails and ends all sessions on success. With no mail server, codes are written to the server log; swapping the single `EmailCodeSender` bean enables real delivery.
- **School board** — Only students of the same school can post; only authors can edit or delete. View counts use a single `update ... + 1`, and comment counts are aggregated rather than stored so they stay correct when accounts are deleted.
- **Time** — Every "today" comes from `Clock` + Asia/Seoul. Tests move the clock to check the 6-hour cache, 15-minute lock, 30-day session expiry, and midnight boundaries.
- **AI tray image** — Uses the Gemini call from the original project (prompt, model, response parsing, 30-second timeout) with a RestClient, the `x-goog-api-key` header, and dish names stored on the server as input. Images are returned as data URLs, not stored.
- **Errors** — Every error is an RFC 9457 Problem Details response with a fixed `code`, so the client picks its message per code.

### Getting started

Requires Docker and JDK 25.

```bash
cp deploy/.env.example deploy/.env   # NEIS_API_KEY, GEMINI_API_KEY
./gradlew bootRun                    # starts PostgreSQL from deploy/compose.local.yaml
./gradlew check                      # formatting, tests, architecture rules
```

- The first run imports all schools from NEIS (a few seconds). Without `GEMINI_API_KEY`, only the AI tray image returns 503. Get a NEIS key at [open.neis.go.kr](https://open.neis.go.kr); without one, NEIS returns sample data only.
- The `local` profile seeds two student accounts at Naju High School (`haneul@example.com`, `bada@example.com`, password `toast-meal-1234`) plus board posts and comments.
- Email codes appear in the server console as `Email code for sign-up: 123456`.
- API docs: http://localhost:8080/swagger-ui/index.html

<a id="korean"></a>

## 한국어

학교 급식 앱 ToastMeal의 API 서버입니다. 모바일 앱은 [ToastMeal-client](https://github.com/yechan0616/ToastMeal-client)에 있습니다.

### 기술 스택

| | |
| --- | --- |
| 언어·프레임워크 | Kotlin 2.3, Spring Boot 4.1, Java 25 |
| 데이터 | PostgreSQL 18 (pg_trgm, jsonb), Spring Data JPA, JdbcTemplate, Flyway |
| 외부 API | NEIS 교육정보 개방 포털 (학교·급식), Google Gemini (급식판 이미지) |
| 보안 | Spring Security (Bearer 토큰), Argon2id |
| 문서 | springdoc-openapi (`public` / `app` 그룹) |
| 품질 | JUnit 5, Testcontainers, ArchUnit, ktlint (Spotless), MockRestServiceServer |

### 구조

```
app.yechan.meal
├── domain/
│   ├── school   학교 검색, NEIS 학교 동기화
│   ├── meal     급식 조회, NEIS 급식 가져오기·캐시, 메뉴 파싱
│   ├── auth     가입(이메일 인증코드), 로그인, 세션, 비밀번호 변경·재설정, 탈퇴
│   ├── user     내 정보, 닉네임, 내 학교
│   ├── rating   급식 별점
│   ├── tray     AI 급식판 이미지 (Gemini)
│   └── post     학교 게시판 글·댓글
└── global/      보안, 예외 처리(Problem Details), NEIS 공통 클라이언트, 시간(Asia/Seoul)
```

도메인마다 `controller → service → repository / entity` 한 방향으로만 의존합니다. `global`은 `domain`을 모르고, controller는 repository·엔티티를 직접 다루지 않으며, 다른 도메인에는 service·dto로만 접근하고, 도메인 사이에 순환이 없다는 규칙을 ArchUnit 테스트로 지킵니다.

| API | 인증 | 용도 |
| --- | --- | --- |
| `/api/v1/public/**` | 없음 | 학교 검색, 급식, 별점 통계 |
| `/api/v1/auth/**` | 없음 / 세션 | 인증코드, 가입, 로그인, 비밀번호 재설정, 로그아웃 |
| `/api/v1/me/**` | 세션 | 내 정보·학교, 비밀번호, 탈퇴, 별점, AI 급식판 이미지 |
| `/api/v1/schools/{id}/posts`, `/api/v1/posts/**`, `/api/v1/comments/**` | 세션 | 학교 게시판 |

### 구현하면서 신경 쓴 것

- **급식 캐시** — 학교 × 주(월요일 시작, 한국 시간) 단위로 언제 가져왔는지 기록합니다. 지난 주는 한 번만, 이번 주와 앞으로의 주는 6시간이 지나면 다시 가져오고, 여러 주는 NEIS 한 번에 받습니다. 다시 가져와도 급식 id가 그대로라 별점이 유지되고, NEIS가 실패하면 저장된 급식으로 응답합니다.
- **메뉴 파싱** — 57개 학교의 실제 급식 1,418건으로 형식을 확인했습니다. `<br/>`로 요리를 나누고, 끝의 `(1.2.5.6)`만 알레르기로 보며(`(1/4)`, `(5,6선택)` 같은 이름 속 괄호는 그대로), 표시 기호(`* - @`)를 지웁니다. 실제 응답을 테스트 fixture로 씁니다.
- **학교 동기화** — 매월(그리고 마지막 동기화가 31일보다 오래되면 기동할 때) 1,000개씩 배치 upsert하고, 학교 코드가 비었거나 중복된 행은 걸러 냅니다.
- **NEIS 키 보호** — NEIS는 키를 쿼리스트링으로 받기 때문에, 요청 URL이 담긴 예외 메시지를 로그와 예외 원인에 남기지 않습니다.
- **로그인** — 비밀번호는 Argon2id, 5번 틀리면 15분 잠금(예외로 끝나는 요청에서도 실패 기록 저장), 없는 이메일도 더미 해시를 비교해 걸리는 시간을 맞춥니다. 세션은 불투명 토큰(`tm_` 접두사)이고 DB에는 SHA-256만 저장하며, 비밀번호를 바꾸면 다른 기기의 세션을 끊습니다.
- **이메일 인증코드** — 가입과 비밀번호 재설정에 6자리 코드를 씁니다. 해시만 저장, 30분 유효, 5번 틀리면 폐기, 30초에 한 번만 재발송. 재설정은 가입하지 않은 이메일에도 같은 응답을 주고, 성공하면 모든 세션을 끊습니다. 메일 서버가 없어 코드는 서버 로그에 찍히고, `EmailCodeSender` 빈 하나만 바꾸면 실제로 발송됩니다.
- **게시판** — 쓰기는 같은 학교만, 수정·삭제는 작성자만 할 수 있습니다. 조회 수는 `update ... + 1` 한 줄로 올리고, 댓글 수는 탈퇴로 댓글이 지워져도 정확하도록 저장하지 않고 집계합니다.
- **시간** — 모든 "오늘"은 `Clock` + Asia/Seoul로 계산하고, 테스트에서 시계를 움직여 6시간 캐시·15분 잠금·30일 세션 만료·자정 경계를 확인합니다.
- **AI 급식판 이미지** — 원본 프로젝트의 Gemini 호출(프롬프트, 모델, 응답 파싱, 30초 제한)을 옮기고, RestClient와 `x-goog-api-key` 헤더, 서버에 저장된 요리 이름을 입력으로 씁니다. 이미지는 저장하지 않고 data URL로 돌려줍니다.
- **오류 응답** — 모든 오류를 RFC 9457 Problem Details + 고정된 `code`로 돌려줘서, 클라이언트가 코드별로 문구를 고릅니다.

### 실행

Docker와 JDK 25가 필요합니다.

```bash
cp deploy/.env.example deploy/.env   # NEIS_API_KEY, GEMINI_API_KEY
./gradlew bootRun                    # deploy/compose.local.yaml의 PostgreSQL이 같이 뜹니다
./gradlew check                      # 포맷, 테스트, 아키텍처 규칙
```

- 처음 실행하면 NEIS에서 전국 학교를 가져옵니다(몇 초). `GEMINI_API_KEY`가 없으면 AI 급식판 이미지만 503으로 응답합니다. NEIS 인증키는 [open.neis.go.kr](https://open.neis.go.kr)에서 발급하며, 키가 없으면 샘플 데이터만 옵니다.
- `local` 프로필에는 나주고등학교 학생 계정 두 개(`haneul@example.com`, `bada@example.com`, 비밀번호 `toast-meal-1234`)와 게시판 글·댓글이 들어갑니다.
- 인증코드는 서버 콘솔의 `Email code for sign-up: 123456` 줄에서 확인합니다.
- API 명세: http://localhost:8080/swagger-ui/index.html
