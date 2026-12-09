# ToastMeal-server

Backend server for ToastMeal. See [ToastMeal-client](https://github.com/yechan0616/ToastMeal-client) for the project overview.

## Tech stack

| Category | Stack |
| --- | --- |
| Language | Kotlin 2.3, Java 25 |
| Framework | Spring Boot 4.1, Spring Security, Spring Data JPA, JdbcTemplate |
| Database | PostgreSQL 18 (pg_trgm, jsonb), Flyway |
| Infra & Deployment | Docker Compose (local PostgreSQL), GitHub Actions (CI); not deployed, runs locally |
| Etc. | Gradle 9 (Kotlin DSL), springdoc-openapi, Argon2id, JUnit 5, Testcontainers, ArchUnit, ktlint (Spotless), NEIS Open API, Google Gemini |

## Architecture

The Expo app calls a REST API with an opaque Bearer token; the server is the only component that talks to NEIS (schools, meals) and Gemini (tray images), and it stores everything in PostgreSQL. Code is split into domain packages (`school`, `meal`, `auth`, `user`, `rating`, `tray`, `post`) plus a shared `global` package, and each domain depends one way: `controller → service → repository / entity`.

## Technical highlights

- **Week-level meal cache** — Fetches are recorded per school × week (KST). Past weeks are fetched once and current weeks refresh after 6 hours, cutting NEIS calls while keeping meal ids stable for ratings.
- **Menu parsing from real data** — Parsing rules were checked against 1,418 real meals from 57 schools, and those responses are the test fixtures, so allergen codes are split reliably from dish names.
- **Session security** — Passwords use Argon2id with a 15-minute lock after 5 failures. Tokens are opaque and stored only as SHA-256 hashes, so a database leak does not expose live sessions.
- **Enforced architecture** — ArchUnit tests block `global → domain` imports, controller access to repositories, and cycles between domains, so the layering cannot drift.
- **Deterministic tests** — Testcontainers runs real PostgreSQL, MockRestServiceServer replaces NEIS and Gemini, and an injected `Clock` lets tests cross cache, lockout, and midnight boundaries.

## API overview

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

## Project structure

```
src/main/kotlin/app/yechan/meal
├── domain/        school, meal, auth, user, rating, tray, post
│   └── <domain>/  controller, service, repository, entity, dto, client, exception
└── global/        security, error, neis, config, common
src/main/resources/db/migration   Flyway migrations
src/test/kotlin                   integration and architecture tests
deploy/                           Docker Compose, env example
```
