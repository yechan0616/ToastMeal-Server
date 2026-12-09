# ToastMeal-server

[English](#english) | [한국어](#korean)

<a id="english"></a>

## English

Backend server for ToastMeal. See [ToastMeal-client](https://github.com/yechan0616/ToastMeal-client) for the project overview.

### Tech stack

| Category | Stack |
| --- | --- |
| Language | Kotlin 2.3, Java 25 |
| Framework | Spring Boot 4.1, Spring Security, Spring Data JPA, JdbcTemplate |
| Database | PostgreSQL 18 (pg_trgm, jsonb), Flyway |
| Infra & Deployment | Docker Compose (local PostgreSQL), GitHub Actions (CI); not deployed, runs locally |
| Etc. | Gradle 9 (Kotlin DSL), springdoc-openapi, Argon2id, JUnit 5, Testcontainers, ArchUnit, ktlint (Spotless), NEIS Open API, Google Gemini |

### Architecture

<!-- TODO: architecture diagram -->
_Diagram: TODO_

The Expo app calls a REST API with an opaque Bearer token; the server is the only component that talks to NEIS (schools, meals) and Gemini (tray images), and it stores everything in PostgreSQL. Code is split into domain packages (`school`, `meal`, `auth`, `user`, `rating`, `tray`, `post`) plus a shared `global` package, and each domain depends one way: `controller → service → repository / entity`.

### Technical highlights

- **Week-level meal cache** — Fetches are recorded per school × week (KST). Past weeks are fetched once and current weeks refresh after 6 hours, cutting NEIS calls while keeping meal ids stable for ratings.
- **Menu parsing from real data** — Parsing rules were checked against 1,418 real meals from 57 schools, and those responses are the test fixtures, so allergen codes are split reliably from dish names.
- **Session security** — Passwords use Argon2id with a 15-minute lock after 5 failures. Tokens are opaque and stored only as SHA-256 hashes, so a database leak does not expose live sessions.
- **Enforced architecture** — ArchUnit tests block `global → domain` imports, controller access to repositories, and cycles between domains, so the layering cannot drift.
- **Deterministic tests** — Testcontainers runs real PostgreSQL, MockRestServiceServer replaces NEIS and Gemini, and an injected `Clock` lets tests cross cache, lockout, and midnight boundaries.

### API overview

Main endpoints only. The full spec is at `/swagger-ui/index.html` when the server is running.

| Method | Endpoint | Description |
| --- | --- | --- |
| GET | `/api/v1/public/schools` | Search schools |
| GET | `/api/v1/public/schools/{schoolId}/meals` | Meals for a week |
| GET | `/api/v1/public/meals/stats` | Meal rating stats |
| POST | `/api/v1/auth/email-codes` | Send an email code (sign-up, password reset) |
| POST | `/api/v1/auth/sign-up` | Create an account |
| POST | `/api/v1/auth/sign-in` | Sign in and get a token |
| PUT | `/api/v1/me/meals/{mealId}/rating` | Rate a meal |
| POST | `/api/v1/me/meals/{mealId}/tray-image` | Generate an AI tray image |
| GET | `/api/v1/schools/{schoolId}/posts` | List school board posts |
| POST | `/api/v1/posts/{postId}/comments` | Add a comment |

### Project structure

```
src/main/kotlin/app/yechan/meal
├── domain/        school, meal, auth, user, rating, tray, post
│   └── <domain>/  controller, service, repository, entity, dto, client, exception
└── global/        security, error, neis, config, common
src/main/resources/db/migration   Flyway migrations
src/test/kotlin                   integration and architecture tests
deploy/                           Docker Compose, env example
```

<a id="korean"></a>

## 한국어

ToastMeal의 백엔드 서버입니다. 프로젝트 소개는 [ToastMeal-client](https://github.com/yechan0616/ToastMeal-client)에 있습니다.

### 기술 스택

| 분류 | 기술 |
| --- | --- |
| 언어 | Kotlin 2.3, Java 25 |
| 프레임워크 | Spring Boot 4.1, Spring Security, Spring Data JPA, JdbcTemplate |
| 데이터베이스 | PostgreSQL 18 (pg_trgm, jsonb), Flyway |
| 인프라·배포 | Docker Compose (로컬 PostgreSQL), GitHub Actions (CI). 배포하지 않고 로컬에서만 실행 |
| 기타 | Gradle 9 (Kotlin DSL), springdoc-openapi, Argon2id, JUnit 5, Testcontainers, ArchUnit, ktlint (Spotless), NEIS 교육정보 개방 포털, Google Gemini |

### 아키텍처

<!-- TODO: architecture diagram -->
_다이어그램: TODO_

Expo 앱은 불투명 Bearer 토큰으로 REST API를 호출하고, NEIS(학교·급식)와 Gemini(급식판 이미지)는 서버만 호출하며, 데이터는 모두 PostgreSQL에 저장합니다. 코드는 도메인 패키지(`school`, `meal`, `auth`, `user`, `rating`, `tray`, `post`)와 공통 `global` 패키지로 나뉘고, 도메인마다 `controller → service → repository / entity` 한 방향으로만 의존합니다.

### 기술 포인트

- **주 단위 급식 캐시** — 학교 × 주(한국 시간)별로 가져온 시각을 기록합니다. 지난 주는 한 번만, 이번 주는 6시간마다 다시 가져와 NEIS 호출을 줄이고, 급식 id가 바뀌지 않아 별점이 유지됩니다.
- **실제 데이터 기반 메뉴 파싱** — 57개 학교의 실제 급식 1,418건으로 파싱 규칙을 확인하고 그 응답을 테스트 fixture로 써서, 요리 이름과 알레르기 번호를 안정적으로 분리합니다.
- **세션 보안** — 비밀번호는 Argon2id로 저장하고 5번 틀리면 15분 잠급니다. 토큰은 불투명 값이고 DB에는 SHA-256 해시만 있어, DB가 유출돼도 살아 있는 세션은 드러나지 않습니다.
- **강제되는 아키텍처 규칙** — `global → domain` 참조, controller의 repository 접근, 도메인 간 순환을 ArchUnit 테스트로 막아 계층 구조가 무너지지 않습니다.
- **결정적인 테스트** — Testcontainers로 실제 PostgreSQL을 띄우고, NEIS·Gemini는 MockRestServiceServer로 대체하며, 주입한 `Clock`으로 캐시·잠금·자정 경계를 검증합니다.

### API 개요

주요 엔드포인트만 적었습니다. 전체 명세는 서버 실행 후 `/swagger-ui/index.html`에서 볼 수 있습니다.

| 메서드 | 엔드포인트 | 설명 |
| --- | --- | --- |
| GET | `/api/v1/public/schools` | 학교 검색 |
| GET | `/api/v1/public/schools/{schoolId}/meals` | 한 주 급식 조회 |
| GET | `/api/v1/public/meals/stats` | 급식 별점 통계 |
| POST | `/api/v1/auth/email-codes` | 이메일 인증코드 발송 (가입, 비밀번호 재설정) |
| POST | `/api/v1/auth/sign-up` | 회원가입 |
| POST | `/api/v1/auth/sign-in` | 로그인, 토큰 발급 |
| PUT | `/api/v1/me/meals/{mealId}/rating` | 급식 별점 주기 |
| POST | `/api/v1/me/meals/{mealId}/tray-image` | AI 급식판 이미지 생성 |
| GET | `/api/v1/schools/{schoolId}/posts` | 학교 게시판 글 목록 |
| POST | `/api/v1/posts/{postId}/comments` | 댓글 쓰기 |

### 프로젝트 구조

```
src/main/kotlin/app/yechan/meal
├── domain/        school, meal, auth, user, rating, tray, post
│   └── <domain>/  controller, service, repository, entity, dto, client, exception
└── global/        security, error, neis, config, common
src/main/resources/db/migration   Flyway 마이그레이션
src/test/kotlin                   통합·아키텍처 테스트
deploy/                           Docker Compose, 환경 변수 예시
```
