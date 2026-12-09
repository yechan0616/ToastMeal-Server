# ToastMeal-server

학교 급식 앱의 API 서버입니다. 내 학교의 급식을 보고, 별점을 주고, AI로 급식판 이미지를 만들고, 학교 게시판에 글을 씁니다.
클라이언트(Expo 앱)는 [ToastMeal-client](https://github.com/yechan0616/ToastMeal-client)에 있습니다.
해커톤에서 만든 [The-Toast/tlqkf](https://github.com/The-Toast/tlqkf)를 다시 설계해 만들었습니다.

## 기술 스택

| | |
| --- | --- |
| 언어·프레임워크 | Kotlin 2.3, Spring Boot 4.1, Java 25 |
| 데이터 | PostgreSQL 18 (pg_trgm, jsonb), Spring Data JPA, JdbcTemplate, Flyway |
| 외부 API | NEIS 교육정보 개방 포털 (학교·급식), Google Gemini (급식판 이미지) |
| 보안 | Spring Security (Bearer 토큰), Argon2id |
| 문서 | springdoc-openapi (`public` / `app` 그룹) |
| 품질 | JUnit 5, Testcontainers, ArchUnit, ktlint (Spotless), MockRestServiceServer |

## 구조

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

## 원본에서 바꾼 것

| 원본 | 다시 만들 때 |
| --- | --- |
| 매주 전국 1만 2천여 학교의 급식을 모두 가져옴 | 누가 요청한 학교·주만 가져와 저장, 6시간 캐시 |
| 메뉴 문자열에서 알레르기 번호를 지움 | 요리별 알레르기 번호(1~19)를 분리해 응답 |
| AI 이미지 API가 공개, 아무 문장이나 프롬프트로 받음, 키를 URL 쿼리로 보냄 | 로그인 사용자만, 서버가 가진 그 급식의 메뉴로만 프롬프트, 키는 헤더로 |
| `.env`·기본 비밀번호 커밋, `ddl-auto: update` | 비밀값은 git 밖 `deploy/.env`, 스키마는 Flyway만 |
| `{ success, data }` 래퍼, 실패도 HTTP 200 | DTO 그대로 응답, 실패는 상태 코드 + Problem Details |
| 게시판 화면 없음, 별점은 API만 | 학교 게시판(글·댓글·조회 수)과 별점 통계 |

## 구현하면서 신경 쓴 것

- **급식 캐시** — 학교 × 주(월요일 시작, 한국 시간) 단위로 언제 가져왔는지 기록합니다. 지난주보다 전의 주는 한 번만, 이번 주와 앞으로의 주는 6시간이 지나면 다시 가져오고, 여러 주는 NEIS 한 번에 받습니다. 다시 가져와도 급식 id는 그대로라 별점이 끊기지 않습니다. NEIS가 실패하면 저장된 급식으로 응답합니다.
- **메뉴 파싱** — 57개 학교의 실제 급식 1,418건으로 형식을 확인했습니다. `<br/>`로 요리를 나누고, 끝의 `(1.2.5.6)`만 알레르기로 보고(`(1/4)`, `(5,6선택)` 같은 이름 속 괄호는 그대로), 앞뒤 표시 기호(`* - @`)를 지웁니다. 실제 응답을 테스트 fixture로 씁니다.
- **학교 동기화** — 매월(그리고 마지막 동기화가 31일보다 오래되면 기동할 때) 1,000개씩 배치 upsert합니다. NEIS 데이터의 학교 코드 공백 행(개교 예정, 해외 학교)과 중복 코드를 걸러 냅니다.
- **NEIS 키 보호** — NEIS는 키를 쿼리스트링으로 받기 때문에, 요청 URL이 담긴 예외 메시지를 로그와 예외 원인에 남기지 않습니다.
- **로그인** — 비밀번호는 Argon2id, 5번 틀리면 15분 잠금(실패 기록은 예외로 끝나는 요청에서도 저장), 없는 이메일도 같은 시간이 걸리게 더미 해시를 비교합니다. 세션은 불투명 토큰(`tm_` 접두사)을 발급하고 DB에는 SHA-256만 저장합니다. 비밀번호를 바꾸면 다른 기기의 세션을 끊습니다.
- **이메일 인증코드** — 가입과 비밀번호 재설정에 6자리 코드를 씁니다. DB에는 해시만 두고, 30분 유효, 5번 틀리면 폐기, 30초에 한 번만 다시 보냅니다. 재설정은 가입하지 않은 이메일에도 같은 응답을 주고, 성공하면 모든 세션을 끊습니다. 메일 서버가 없어 코드는 서버 로그에 찍힙니다(`EmailCodeSender` 빈 하나만 바꾸면 실제 발송).
- **게시판** — 쓰기는 같은 학교만, 수정·삭제는 작성자만 할 수 있습니다. 조회 수는 `update ... + 1` 한 줄로 올리고, 댓글 수는 탈퇴로 댓글이 지워져도 정확하도록 저장하지 않고 집계합니다.
- **시간** — 모든 "오늘"은 `Clock` + Asia/Seoul로 계산하고, 테스트는 시계를 움직여 6시간 캐시·15분 잠금·30일 세션 만료·자정 경계를 확인합니다.
- **AI 급식판 이미지** — 원본에서 동작을 확인한 Gemini 호출(프롬프트, 모델, 응답 파싱, 30초 제한)은 그대로 옮기고, 전송 방식(RestClient, `x-goog-api-key` 헤더)과 입력(서버에 저장된 요리 이름)만 바꿨습니다. 이미지는 저장하지 않고 data URL로 돌려줍니다.
- **오류 응답** — 모든 오류를 RFC 9457 Problem Details + 고정된 `code`로 돌려줘서, 클라이언트가 문구를 코드별로 고릅니다.

## 실행

Docker와 JDK 25가 필요합니다.

```bash
cp deploy/.env.example deploy/.env   # NEIS_API_KEY, GEMINI_API_KEY
./gradlew bootRun                    # deploy/compose.local.yaml의 PostgreSQL이 같이 뜹니다
./gradlew check                      # 포맷, 테스트, 아키텍처 규칙
```

- 처음 실행하면 NEIS에서 전국 학교를 가져옵니다(몇 초). `GEMINI_API_KEY`가 없으면 AI 급식판 이미지만 503으로 응답하고 나머지는 동작합니다. NEIS 인증키는 [open.neis.go.kr](https://open.neis.go.kr)에서 발급합니다. 키가 없으면 샘플 데이터만 옵니다.
- local 프로필에는 예시 데이터가 들어갑니다: 나주고등학교 학생 계정 두 개(`haneul@example.com`, `bada@example.com`, 비밀번호 `toast-meal-1234`)와 게시판 글·댓글.
- 새로 가입하거나 비밀번호를 재설정할 때 인증코드는 서버 콘솔의 `Email code for sign-up: 123456` 줄에서 확인합니다.
- API 명세는 실행 후 http://localhost:8080/swagger-ui/index.html 에서 볼 수 있습니다.
