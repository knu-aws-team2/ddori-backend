# backend

dodam-safe(가칭) 백엔드 레포다.

서비스 소개, 기능 목록, 기술 결정은 [docs 레포](https://github.com/knu-aws-team2/docs)에 있다.

- 무엇을 만드는지: [FEATURES.md](https://github.com/knu-aws-team2/docs/blob/main/FEATURES.md)
- 왜 이렇게 나눴는지: [ADR 0001](https://github.com/knu-aws-team2/docs/blob/main/decisions/0001-backend-runtime.md)

## 지금 상태

기능은 이슈 순서대로 추가한다. 무엇이 끝났는지는 [이슈 목록](https://github.com/knu-aws-team2/backend/issues?q=is%3Aissue)에서 본다.

## 구성

| 부분 | 실행 위치 | 하는 일 |
|---|---|---|
| Spring Boot | EC2 | API, 응답 저장, Bedrock·Polly 호출, 보호자 알림 |
| Lambda (`lambda/`) | AWS Lambda | 재난문자 수집 |

## 개발 환경

| 항목 | 버전·도구 |
|---|---|
| Spring Boot | 4.1.2 |
| Java | 21 (Amazon Corretto) |
| 빌드 | Gradle, Groovy 문법. 프로젝트에 들어 있는 `gradlew`를 쓴다. |
| 패키지 | `com.knuawsteam2.backend` |
| DB | PostgreSQL 17. 로컬은 Docker로 띄운다. |
| 컨테이너 | Docker Desktop |
| IDE | IntelliJ IDEA |
| Lambda | Python. 버전은 #13에서 정한다. |

Spring Boot 4는 3.x와 달라진 부분이 있다. 3.x 기준 자료의 코드가 그대로 안 되면 버전 차이부터 확인한다.

### 설치

JDK는 EC2, Lambda와 같은 Amazon Corretto 21로 맞춘다. 다른 JDK가 있으면 IntelliJ의 Project SDK를 Corretto 21로 바꾼다.

| OS | 설치 |
|---|---|
| macOS | `brew install --cask corretto@21` |
| Windows | `winget install Amazon.Corretto.21.JDK` |

로컬 DB와 테스트에 Docker를 쓴다. [Docker Desktop](https://www.docker.com/products/docker-desktop/)을 설치한다.

빌드는 macOS에서 `./gradlew build`, Windows에서 `gradlew.bat build`로 한다. Gradle은 따로 설치하지 않는다.

### 로컬 실행

1. DB를 띄운다.

   ```
   docker compose up -d
   ```

2. 서버를 실행한다. macOS는 `./gradlew bootRun`, Windows는 `gradlew.bat bootRun`. IntelliJ에서는 `BackendApplication`을 실행해도 된다.
3. 로그에 `HikariPool-1 - Start completed`가 나오면 DB에 연결된 것이다.

비밀 값은 레포 루트의 `.env`에 넣으면 서버가 읽는다. 변수 이름은 `.env.example`을 본다.

DB 접속 정보는 `compose.yaml`과 `application.yml`에 있다. 다른 DB에 붙일 때는 코드를 바꾸지 않고 환경변수 `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`를 넣는다.

| 명령 | 하는 일 |
|---|---|
| `docker compose stop` | DB를 끈다. 데이터는 남는다. |
| `docker compose down -v` | DB와 데이터를 모두 지운다. |

### DB 마이그레이션

테이블은 Flyway로 관리한다. 서버를 켜면 Flyway가 `src/main/resources/db/migration`의 SQL 중 아직 실행하지 않은 파일을 번호 순서대로 실행한다. JPA는 테이블을 만들지 않고 엔티티와 테이블이 맞는지만 확인한다(`ddl-auto: validate`).

- 파일 이름은 `V{번호}__{설명}.sql`이다. (예: `V2__create_disaster_message.sql`)
- 새 파일을 만들기 전에 `main`을 pull해서 마지막 번호를 확인하고 다음 번호를 쓴다.
- 머지된 파일은 고치지 않는다. 테이블을 바꿀 때는 새 파일을 추가한다.

### 테스트

테스트는 Testcontainers로 PostgreSQL 컨테이너를 따로 띄워서 쓴다. `docker compose up` 없이 Docker만 켜져 있으면 된다.

## API 명세

Swagger로 제공한다. 로컬에서 실행한 뒤 http://localhost:8080/swagger-ui/index.html 에서 본다.

## 인증

Spring Security를 쓴다. 새로 만든 API는 기본으로 로그인이 필요하고, 로그인하지 않고 부르면 `401`(`code`: `UNAUTHORIZED`)을 돌려준다. 로그인 없이 열어 둘 주소는 `global/security/SecurityConfig`의 `permitAll()` 목록에 HTTP 메서드와 경로를 하나씩 추가한다. `/api/auth/**`처럼 넓게 열지 않는다.

로그인하면 서버가 JWT(access token)를 발급한다. 보호된 API는 이 토큰을 헤더에 붙여 부른다.

```
POST /api/auth/guardian/login  {"loginId": "...", "password": "..."}
→ 200 {"accessToken": "eyJ...", "expiresIn": 86400}

GET /api/guardians/me
Authorization: Bearer eyJ...
```

- 토큰은 HS256으로 서명한다. 유효기간은 보호자 `jwt.access-token-expiry`(기본 24시간), 아이 `jwt.child-access-token-expiry`(기본 30일)다. 아이 토큰은 재난이 났을 때 로그아웃돼 있지 않게 길게 둔다. refresh token은 아직 없다.
- 서명 키는 환경변수 `JWT_SECRET`(32바이트 이상, Base64)으로 넣는다. 기본값이 없어서, 로컬에서는 `.env`에 넣어야 서버가 뜬다. 키가 없거나 32바이트보다 짧으면 서버가 뜨지 않는다. 만드는 법: `openssl rand -base64 32`
- 토큰의 `sub`는 사용자 id, `role`은 역할(`GUARDIAN` 또는 `CHILD`)이다. 보호자 1번과 아이 1번은 `role`로 구분한다. 컨트롤러에서는 `@AuthenticationPrincipal Jwt jwt`로 받아 `JwtSubjects.userId(jwt)`로 id를 꺼낸다. `sub`가 숫자가 아니면 `401`(`UNAUTHORIZED`)이다. 요청 값으로 id를 받지 않는다.
- 로그인 실패는 아이디가 없을 때와 비밀번호가 틀릴 때 모두 `401`(`code`: `INVALID_CREDENTIALS`)이다.
- 역할마다 부를 수 있는 경로는 `SecurityConfig`에서 `hasRole`로 막는다. 지금은 `/api/guardians/**`를 `GUARDIAN`만, `/api/children/**`를 `CHILD`만 부를 수 있다. 역할이 맞지 않으면 `403`(`code`: `FORBIDDEN`)이다.

**아이 로그인**

아이는 아이디·비밀번호가 없다. 보호자가 아이를 등록하거나 코드를 재발급하면 6자리 연결 코드를 받고, 아이 기기에서 그 코드로 로그인한다.

```
POST /api/guardians/me/children  {"name": "김아이", "regionName": "대구광역시 북구"}   (보호자 토큰)
→ 201 {"id": 10, "name": "김아이", "regionName": "대구광역시 북구", "linkCode": "482913", "linkCodeExpiresAt": "..."}

POST /api/auth/child/login  {"linkCode": "482913"}           (토큰 없음)
→ 200 {"accessToken": "eyJ...", "expiresIn": 2592000}
```

- 코드는 10분 동안 한 번만 쓸 수 있다. 로그인에 쓰거나 재발급하면 이전 코드는 바로 못 쓴다.
- 코드가 없거나 만료됐거나 이미 썼으면 모두 `401`(`code`: `INVALID_LINK_CODE`)이다.

**아이 지역과 재난 알림 조회**

아이를 등록할 때 지역을 함께 고른다. 지역은 `GET /api/regions`가 돌려주는 목록의 값만 받는다. 없거나 목록 밖이면 `400`(`code`: `INVALID_INPUT`)이다.

```
GET /api/regions                          (로그인한 사용자 누구나)
→ 200 [{"sido": "대구광역시", "regions": ["대구광역시 중구", "대구광역시 북구", ...]}, ...]

GET /api/children/me                      (아이 토큰)
→ 200 {"id": 10, "name": "김아이", "regionName": "대구광역시 북구"}

GET /api/children/me/alerts               (아이 토큰)
→ 200 [{"id": 3, "disasterType": "...", "emergencyStep": "...", "issuedAt": "...", "conversionStatus": "DONE",
        "easyMessage": "...", "terms": [{"word": "...", "meaning": "..."}], "originalMessage": "..."}]
```

- `/api/children/me/alerts`는 최근 7일 안에 온 알림 중 아이 지역에 해당하는 것을 최신순으로 최대 20건 돌려준다. 지역이 없는 옛 아이는 빈 목록이다.
- `/api/children/me/alerts/{alertId}`는 한 건을 돌려준다. 기간 제한은 없다. 목록과 같은 필드에 `myReply`(내가 남긴 응답, 없으면 `null`)가 더해진다. 목록에는 `myReply`가 없다. 없는 알림, 내 지역이 아닌 알림, 지역이 없는 아이는 `404`(`code`: `ALERT_NOT_FOUND`)이다.
- 수신 규칙: 알림의 수신 지역을 쉼표로 나눠 띄어쓰기 단위로 앞부분이 같으면 받는다. `전체`와 옛 시도 이름 별칭도 받는다.
- 쉬운 말 변환이 끝나기 전(`PENDING`)이나 실패(`FAILED`)면 `easyMessage`에 재난 종류별 기본 문장을 넣고 `terms`는 빈 배열이다.

**아이 응답**

아이는 받은 알림에 "괜찮아요"(`SAFE`)나 "도와줘요"(`HELP`)로 답한다. 위치는 `HELP`에만 붙인다.

```
PUT /api/children/me/alerts/3/reply       (아이 토큰)
{"status": "SAFE"}
→ 200 {"alertId": 3, "status": "SAFE", "location": null, "respondedAt": "..."}

{"status": "HELP", "location": {"latitude": 35.8858, "longitude": 128.5828, "accuracyMeters": 25.0}}
→ 200 {"alertId": 3, "status": "HELP", "location": {"latitude": 35.8858, "longitude": 128.5828, "accuracyMeters": 25.0}, "respondedAt": "..."}
```

- 알림마다 아이의 응답은 한 줄이고, 마지막에 보낸 값이 지금 상태다. 처음이든 바꾼 것이든 `200`이다.
- 위치는 `HELP`에만 붙일 수 있다. `SAFE`에 위치를 보내면 `400`(`code`: `LOCATION_NOT_ALLOWED`)이다.
- `HELP`를 위치 없이 다시 보내면 이전 위치가 남는다. `SAFE`로 바꾸면 위치가 지워진다.
- 같은 값을 다시 보내도 안전하다. `respondedAt`은 바뀌지 않는다.
- 없는 알림, 내 지역이 아닌 알림, 지역이 없는 아이는 `404`(`code`: `ALERT_NOT_FOUND`)이다.

**프론트엔드에서 지킬 것**

- `/api/auth/**`(가입, 로그인)에는 토큰을 붙이지 않는다. 잘못되거나 만료된 토큰이 붙어 있으면 열린 주소라도 `401`(`UNAUTHORIZED`)이 난다.
- `UNAUTHORIZED`를 받으면 저장한 토큰을 지우고 로그인 화면으로 보낸다. `INVALID_CREDENTIALS`, `INVALID_LINK_CODE`는 입력을 다시 받는다.
- `FORBIDDEN`은 다른 역할의 화면으로 잘못 들어간 경우다. 토큰을 지우지 않는다.

## 에러 응답

에러는 [RFC 9457](https://www.rfc-editor.org/rfc/rfc9457)의 `ProblemDetail` 형식에 `code` 필드를 더해 응답한다. 프론트엔드는 `detail` 문구가 아니라 `code`로 분기한다.

```json
{
  "status": 409,
  "title": "Conflict",
  "detail": "이미 사용 중인 아이디예요.",
  "instance": "/api/auth/guardian/signup",
  "code": "DUPLICATE_LOGIN_ID"
}
```

입력값 검증에 실패하면 `code`는 `INVALID_INPUT`이고, 필드별 메시지를 `errors`에 담는다. `errors`의 순서는 정해져 있지 않다.

```json
"errors": [
  {"field": "loginId", "message": "아이디는 영문 소문자와 숫자로 4~20자여야 해요."}
]
```

그 밖의 에러도 같은 형식으로 나간다.

| 상황 | `code` |
|---|---|
| 우리가 정한 에러 | `ErrorCode`의 이름 (예: `DUPLICATE_LOGIN_ID`) |
| Spring MVC가 내는 오류 (405, 415 등) | HTTP 상태 이름 (예: `METHOD_NOT_ALLOWED`, `UNSUPPORTED_MEDIA_TYPE`) |
| 처리하지 못한 예외 | `INTERNAL_ERROR` (500). 원인은 서버 로그에만 남기고 응답에는 넣지 않는다. |

새 에러를 추가할 때는 다음과 같이 한다.

1. `global/exception/ErrorCode`에 상태 코드와 메시지를 추가한다.
2. `BusinessException`을 상속한 예외를 만들어 던진다. (예: `account/DuplicateLoginIdException`)
3. 예외 처리기(`GlobalExceptionHandler`)는 고치지 않아도 된다.

요청 객체나 예외 메시지(`e.getMessage()`)를 로그로 남길 때는 비밀번호 같은 입력값이 들어가지 않는지 확인한다.

## 작업 방법

이 레포의 규칙은 [AGENTS.md](AGENTS.md)에 있다.
