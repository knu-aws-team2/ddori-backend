# 개발 가이드

DDORI(또리) 백엔드 레포다.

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
| CloudFormation 템플릿 (`infra/`) | 로컬에서 AWS CLI로 배포 | AWS 리소스 생성. 사용법은 [infra/README.md](../infra/README.md) |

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
| Lambda | Python 3.13 (Lambda 런타임 `python3.13`) |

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
- 예외: 행동 카드와 대피소 초기 데이터는 반복 마이그레이션 `R__seed_action_cards.sql`, `R__seed_shelters.sql`이다. 내용이 바뀌면 Flyway가 다음 실행 때 다시 실행하므로, 이 파일들은 고쳐도 된다. 버전 마이그레이션이 모두 끝난 뒤에 실행된다.

### 테스트

테스트는 Testcontainers로 PostgreSQL 컨테이너를 따로 띄워서 쓴다. `docker compose up` 없이 Docker만 켜져 있으면 된다.

PR을 올리거나 `main`에 push하면 GitHub Actions(`.github/workflows/ci.yml`)가 `./gradlew build`와 Lambda 테스트(`pytest`)를 돌린다. 결과는 PR의 Checks 탭에서 본다. Spring 테스트가 실패하면 테스트 리포트를 Actions 실행 화면의 Artifacts(`test-report`)에서 내려받을 수 있다.

## API 명세

Swagger로 제공한다. 로컬에서 실행한 뒤 http://localhost:8080/swagger-ui/index.html 에서 본다. 배포 서버는 https://d26wvag35pe5uj.cloudfront.net/swagger-ui/index.html 이다.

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
- 토큰의 `sub`는 사용자 id, `role`은 역할(`GUARDIAN`, `CHILD`, `ADMIN`)이다. 보호자 1번과 아이 1번과 관리자 1번은 `role`로 구분한다. 컨트롤러에서는 `@AuthenticationPrincipal Jwt jwt`로 받아 `JwtSubjects.userId(jwt)`로 id를 꺼낸다. `sub`가 숫자가 아니면 `401`(`UNAUTHORIZED`)이다. 요청 값으로 id를 받지 않는다. 사용자 id(`sub`)를 쓰는 API는 역할 경로(`/api/guardians/**`, `/api/children/**`, `/api/admin/**`) 아래에 둔다.
- 로그인 실패는 아이디가 없을 때와 비밀번호가 틀릴 때 모두 `401`(`code`: `INVALID_CREDENTIALS`)이다.
- 역할마다 부를 수 있는 경로는 `SecurityConfig`에서 `hasRole`로 막는다. 지금은 `/api/guardians/**`를 `GUARDIAN`만, `/api/children/**`를 `CHILD`만, `/api/admin/**`를 `ADMIN`만 부를 수 있다. 시연용 모의 재난문자 API(`/api/mock/**`)도 `ADMIN`만 부른다. 배포 서버에서 아무나 알림을 만들고 쉬운 말 변환 호출을 일으키지 못하게 막는다. 역할이 맞지 않으면 `403`(`code`: `FORBIDDEN`)이다.

**관리자 로그인**

관리자는 가입 API가 없다. 서버를 띄울 때 설정한 아이디와 비밀번호로 계정을 만든다. 로그인은 `POST /api/auth/admin/login`(`{"loginId", "password"}`)이고 응답은 보호자와 같다. 토큰으로 `GET /api/admin/me`를 부르면 `{"id", "loginId"}`를 돌려준다.

**훈련 문제 후보 만들기**

`POST /api/admin/training/question-candidates`(`{"topic", "oxCount", "multipleChoiceCount", "orderingCount"}`)는 주제로 행동요령 근거를 찾아 문제 후보를 만들고, 검증을 통과한 `candidates`와 빠진 `rejections`를 돌려준다. 레슨이 없어도 된다. 레슨은 관리자가 후보를 검수한 뒤 문제와 함께 저장할 때 만든다. 후보는 저장하지 않고 15초에서 20초쯤 걸린다. 주제는 비울 수 없고 200자까지다. 유형마다 0개에서 4개, 합쳐 1개에서 6개다(`AI_QUIZ_MAX_PER_TYPE`, `AI_QUIZ_MAX_TOTAL_QUESTIONS`로 바꿀 수 있다). 요청 수를 넘었거나 요청하지 않은 유형의 문제는 `candidates`와 `rejections` 어디에도 넣지 않고 버린다. 그래서 `generatedCount`가 `candidates` 수와 `rejectedCount`의 합보다 클 수 있다. 오류는 주제가 비었거나 200자를 넘거나 수가 범위를 벗어나면 `400`(`INVALID_INPUT`), 근거를 찾지 못하면 `422`(`GROUNDING_NOT_FOUND`), 검색이나 생성이 실패하면 `502`(`QUESTION_GENERATION_FAILED`), 생성기가 없으면 `503`(`QUESTION_GENERATION_UNAVAILABLE`)이다. `AI_RETRIEVAL_PROVIDER`를 비워 두면 `AWS_BEDROCK_ENABLED`가 `true`일 때 `bedrock`, 아니면 `fake`다. `fake`면 `fake://`로 시작하는 고정 근거를 쓴다.

`GET /api/admin/training/sections`는 관리자 화면에서 레슨을 넣을 섹션을 고르고, 이미 있는 레슨과 주제를 볼 때 쓴다. 섹션(`id`, `code`, `title`, `disasterGroup`, `displayOrder`)마다 레슨 목록(`id`, `step`, `title`, `topic`)을 `step` 순서로 준다. 아이 진행 상태는 없다.

`GET /api/admin/training/sections/{sectionId}/topic-suggestions`는 섹션에 연결된 행동요령 원문의 소제목 중 아이 훈련에 맞는 추천 주제를 `[{"topic", "sourceId", "used"}]` 목록으로 돌려준다. AI를 부르지 않고 서버가 들고 있는 원문 목록에서 바로 응답하며, 이미 이 섹션의 레슨 주제로 쓴 항목은 공백 차이를 무시하고 비교해 `used: true`로 표시한다. 없는 섹션은 `404`(`SECTION_NOT_FOUND`)다.

`POST /api/admin/training/lessons`(`{"sectionId", "title", "topic", "questions"}`)는 검수를 끝낸 레슨과 문제 4개를 한 번에 저장하고 `201`을 돌려준다. 문제 4개를 다 갖춘 레슨만 생기므로, 문제가 없는 레슨이 아이 학습 경로에 보이지 않는다. `questions`의 항목은 후보 응답과 같은 이름(`type`, `question`, `options`, `answer`, `explanation`, `sourceId`, `sourceQuote`)을 쓴다.

- 레슨은 섹션의 마지막 단계 다음(`step` = 마지막 단계 + 1)에 붙고, 저장하면 바로 아이에게 보인다. 같은 섹션에 동시에 저장해도 섹션 행을 잠가서 단계가 겹치지 않는다.
- 문제는 후보 생성 때와 같은 규칙으로 형식을 검사하고, 근거 문장(`sourceQuote`)이 원문 파일(`sourceId`)에 있는지 대조한다. 관리자가 고친 문제도 같다. 순서 맞추기는 보기를 정답 순서로 저장한다.
- 하나라도 실패하면 아무것도 저장하지 않고 `422`(`INVALID_QUESTION`)를 돌려준다. `rejections`에 실패한 문제의 위치(`index`, 0부터)와 `type`, `reason`을 모두 담는다. `reason`은 후보의 거절 이유와 같은 값이고, 같은 문제가 두 번 있으면 `DUPLICATE`다.
- 제목은 아이 학습 경로에 그대로 보이므로 중간점과 줄표를 쓸 수 없다.
- 그 밖의 오류는 제목(100자)이나 주제(200자)가 비었거나 길거나 제목에 중간점이나 줄표가 있거나 문제가 4개가 아니면 `400`(`INVALID_INPUT`), 없는 섹션은 `404`(`SECTION_NOT_FOUND`)다. 로그에는 레슨 id, 섹션 id, 단계, 저장한 문제 수만 남긴다.

- 로컬은 `.env`에 `ADMIN_LOGIN_ID`(영문 소문자와 숫자 4~20자)와 `ADMIN_PASSWORD`(공백 없는 8~64자)를 넣고 서버를 시작한다. 둘 다 넣거나 둘 다 비워야 하고, 비워 두면 관리자를 만들지 않는다.
- 배포 서버는 Parameter Store `/dodam/backend/`에 `ADMIN_LOGIN_ID`(String)와 `ADMIN_PASSWORD`(SecureString)를 넣고 서비스를 재시작한다.
- 비밀번호를 바꾸려면 `ADMIN_PASSWORD` 값을 바꾸고 재시작한다. 설정을 지워도 이미 만든 계정은 남는다.
- `ADMIN_LOGIN_ID`를 바꾸면 새 관리자가 만들어지고, 예전 계정도 남아서 계속 로그인할 수 있다. 관리자를 지우는 기능은 없어서 DB에서 행을 직접 지운다.
- 아이디는 `^[a-z0-9]{4,20}$`, 비밀번호는 공백 없는 출력 가능한 ASCII 8~64자여야 한다. 형식이 틀리면 서버가 뜨지 않는다.
- `ADMIN_PASSWORD`에는 `$`와 `\`를 쓰지 않는다. Spring이 값 안의 `${...}`를 다시 풀고 `.env`도 properties처럼 읽어서, 저장되는 비밀번호가 입력한 값과 달라질 수 있다.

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
→ 200 {"id": 10, "name": "김아이", "regionName": "대구광역시 북구", "totalPoints": 30, "level": 2, "levelTitle": "꼬마 대원"}

GET /api/children/me/alerts               (아이 토큰)
→ 200 [{"id": 3, "disasterType": "...", "emergencyStep": "...", "issuedAt": "...", "conversionStatus": "DONE",
        "easyMessage": "...", "terms": [{"word": "...", "meaning": "..."}], "originalMessage": "...",
        "remindCount": 1, "lastRemindedAt": "2026-11-25T03:20:00.123456Z"}]
```

- `/api/children/me/alerts`는 최근 7일 안에 아이 등록 이후로 발송된(`issuedAt >= max(현재 - 7일, child.createdAt)`) 알림 중 아이 지역에 해당하는 것을 최신순으로 최대 20건 돌려준다. 지역이 없는 옛 아이는 빈 목록이다.
- `/api/children/me/alerts/{alertId}`는 한 건을 돌려준다. 목록과 같이 최근 7일 안에 아이 등록 이후로 발송된 알림만 볼 수 있다. 목록과 같은 필드에 `myReply`(내가 남긴 응답, 없으면 `null`)와 `actionCards`(따라 하기 행동 카드)가 더해진다. 목록에는 둘 다 없다. 없는 알림, 내 지역이 아닌 알림, 7일이 지난 알림, 아이 등록 이전에 발송된 알림, 지역이 없는 아이는 `404`(`code`: `ALERT_NOT_FOUND`)이다.
- `remindCount`는 이 아이가 받은 재알림 횟수, `lastRemindedAt`은 마지막 재알림 시각이다. 재알림 대상 줄이 없으면 `0`과 `null`이다. 목록과 단건 모두 있다. 아이 앱은 `lastRemindedAt`이 전에 본 값보다 늦으면 알림을 다시 띄운다.
- 수신 규칙: 알림의 수신 지역을 쉼표로 나눠 띄어쓰기 단위로 앞부분이 같으면 받는다. `전체`와 옛 시도 이름 별칭도 받는다.
- 쉬운 말 변환이 끝나기 전(`PENDING`)이나 실패(`FAILED`)면 `easyMessage`에 재난 종류별 기본 문장을 넣고 `terms`는 빈 배열이다.

**행동 카드**

단건 알림에는 재난 종류에 맞는 행동 카드가 순서대로 들어 있다. 아이는 한 장씩 보며 따라 한다.

```
GET /api/children/me/alerts/3             (아이 토큰)
→ 200 {"id": 3, "disasterType": "지진", ..., "myReply": null,
       "actionCards": [{"step": 1, "text": "책상 밑으로 들어가 다리를 잡아요"}, ...]}
```

- 카드는 재난 종류(`disasterType`)로만 고른다. 재난문자 내용은 보지 않는다.
- 카드 묶음은 지진(`지진`), 비·물(`호우`, `홍수`, `태풍`, `산사태`), 불(`화재`), 더위(`폭염`) 4개다. 그 밖의 재난 종류는 빈 배열이다.
- 카드 문장과 근거 원문은 [data/action-cards/cards.md](../data/action-cards/cards.md)에 있다. 카드를 바꿀 때는 이 파일과 `R__seed_action_cards.sql`을 같이 고친다.

**음성 읽기**

알림 안내 문장을 소리로 읽어 준다. 글을 읽기 어려운 아이를 위한 기능이다.

```
GET /api/children/me/alerts/3/voice       (아이 토큰)
→ 200  Content-Type: audio/mpeg, Cache-Control: no-store, 본문은 MP3 바이트
```

- 읽는 문장은 알림의 `easyMessage`와 같다. 변환이 끝났으면 쉬운 말, `PENDING`이나 `FAILED`면 재난 종류별 기본 문장이다. 알림 단건과 같은 기준(최근 7일, 아이 등록 이후 발송, 내 지역)으로 찾는다.
- 같은 문장은 서버 메모리에 기억해서 다시 합성하지 않는다. 서버를 다시 띄우면 비워진다.
- 오류는 아래 표와 같다.

| 상태 | `code` | 언제 |
|---|---|---|
| `401` | `UNAUTHORIZED` | 토큰이 없거나 토큰의 아이가 없다. |
| `403` | `FORBIDDEN` | 보호자나 관리자 토큰이다. |
| `404` | `ALERT_NOT_FOUND` | 없는 알림, 내 지역이 아닌 알림, 7일이 지난 알림, 아이 등록 이전에 발송된 알림, 지역이 없는 아이. |
| `502` | `VOICE_SYNTHESIS_FAILED` | 음성을 만들지 못했다. |
| `503` | `VOICE_UNAVAILABLE` | 음성 기능이 꺼져 있다(`VOICE_PROVIDER=none`). |

- 프론트엔드: `<audio src>`에는 `Authorization` 헤더가 붙지 않아서 주소를 바로 꽂을 수 없다. API 클라이언트로 받아 `blob`으로 만든 뒤 `URL.createObjectURL`로 재생한다. `502`나 `503`이면 브라우저 음성(`speechSynthesis`)으로 읽는다. `Accept: audio/mpeg`로 불러도 오류는 JSON(`code`)으로 온다.
- 로컬: `VOICE_PROVIDER` 기본값은 `none`이라 `503`이다. `fake`는 AWS 없이 짧은 가짜 MP3를 돌려준다. `polly`는 `aws login`으로 로컬 자격 증명을 만들고 `AWS_REGION`을 넣어야 한다. 자격 증명 설정은 [AWS SDK 설정과 로컬 자격 증명](#aws-sdk-설정과-로컬-자격-증명)에 있다.
- 테스트는 `src/test/resources/application.properties`가 `alert.voice.provider=fake`로 정해서 실제 Polly를 부르지 않는다. 셸에 `VOICE_PROVIDER`가 있어도 같다.
- 문장은 로그에 남기지 않는다.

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
- 응답할 수 있는 알림은 목록과 같이 최근 7일 안에 아이 등록 이후로 발송된 것이다(`issuedAt` 기준). 7일이 지났거나 아이 등록 이전에 발송된 알림에 보내면 저장하지 않고 `404`(`code`: `ALERT_NOT_FOUND`)이다. 이미 남긴 응답도 바꿀 수 없다.
- 없는 알림, 내 지역이 아닌 알림, 지역이 없는 아이도 `404`(`code`: `ALERT_NOT_FOUND`)이다.

**아이 훈련 학습 경로**

아이는 재난 유형별 섹션 목록과 각 섹션의 진행률, 레슨별 상태를 조회한다.

```
GET /api/children/me/training/sections    (아이 토큰)
→ 200
[
  {
    "id": 1, "code": "EARTHQUAKE", "title": "흔들흔들! 지진에서 살아남기",
    "disasterGroup": "지진", "displayOrder": 1,
    "completedLessonCount": 1, "totalLessonCount": 2,
    "lessons": [
      {"id": 1, "step": 1, "title": "집에서 흔들릴 때", "status": "COMPLETED", "isNew": false},
      {"id": 2, "step": 2, "title": "밖으로 나갈 때", "status": "AVAILABLE", "isNew": false}
    ]
  }
]
```

- 섹션은 행동 카드 묶음과 같은 4개(`EARTHQUAKE`, `WATER`, `FIRE`, `HEAT`)를 `displayOrder` 순서로 돌려준다.
- 레슨 상태(`status`)는 DB에 저장하지 않고 아이의 완료 기록으로 계산한다: 완료한 레슨은 `COMPLETED`, 아직 완료하지 않은 레슨 중 가장 앞선 단계는 `AVAILABLE`, 그 뒤는 `LOCKED`다.
- `isNew`는 아이가 섹션의 레슨을 다 끝낸 뒤 더해진 레슨인지 알려 준다. 프론트는 `AVAILABLE` 레슨의 값으로 "새 레슨 도착!"을 보여 준다. ([docs TRAIN-01](https://github.com/knu-aws-team2/docs/blob/main/FEATURES.md#train-01-학습-경로))
  - 아이가 그 섹션에서 마지막으로 레슨을 끝낸 시각보다 레슨이 나중에 만들어졌으면 `true`다. 레슨은 단계 순서대로만 끝낼 수 있고 새 레슨은 늘 마지막 단계 다음에 붙어서, 이 조건이 "섹션을 다 끝낸 뒤 생긴 레슨"과 같다.
  - 그 섹션에서 끝낸 레슨이 없으면 모두 `false`다. 끝낸 레슨도 늘 `false`다.
  - 새 레슨이 여럿이면 `LOCKED` 레슨도 `true`다. 새 레슨 하나를 끝내면 남은 레슨은 `false`가 된다.
  - 열어 보기만 한 것은 기록하지 않는다. 끝내야 `false`가 된다.
  - 하던 중에 더해진 레슨은 그 앞 레슨을 끝내도 `false`다. 섹션을 다 끝낸 뒤 생긴 레슨만 새 레슨이다.
- 토큰의 아이가 없으면 `401`(`code`: `UNAUTHORIZED`), 보호자 토큰이면 `403`(`code`: `FORBIDDEN`)이다.

**아이 훈련 레슨 문제 조회**

아이는 잠금이 풀린 레슨의 문제 4개를 정답·해설과 함께 조회한다. 채점과 틀린 문제 다시 풀기는 프론트엔드가 처리한다.

```
GET /api/children/me/training/lessons/2   (아이 토큰)
→ 200
{
  "id": 2, "sectionId": 1, "sectionCode": "EARTHQUAKE",
  "step": 2, "title": "밖으로 나갈 때", "status": "AVAILABLE",
  "questions": [
    {
      "id": 5, "questionOrder": 1, "type": "OX",
      "question": "지진이 나면 엘리베이터를 타고 나가요.",
      "options": ["O", "X"], "answer": ["X"],
      "explanation": "엘리베이터가 멈출 수 있어 계단으로 가요."
    },
    {
      "id": 8, "questionOrder": 4, "type": "ORDERING",
      "question": "지진이 났을 때 행동 순서를 맞춰 보세요.",
      "options": ["넓은 곳으로 가요", "책상 밑으로 들어가요", "계단으로 밖으로 나가요"],
      "answer": ["책상 밑으로 들어가요", "계단으로 밖으로 나가요", "넓은 곳으로 가요"],
      "explanation": "몸을 지키고 계단으로 나와 넓은 곳으로 가요."
    }
  ]
}
```

- 문제 유형은 `OX`, `MULTIPLE_CHOICE`, `ORDERING`이다. `answer`는 `options`에 있는 문자열 그대로이며, `ORDERING`은 올바른 순서대로 담긴다.
- 정답 위치가 드러나지 않게 `MULTIPLE_CHOICE`와 `ORDERING`의 `options`는 내려줄 때 서버에서 섞는다. `ORDERING`은 `options`가 `answer`와 다른 순서로 내려가도록 보장한다. `OX`는 섞지 않고 저장된 순서 그대로 내려준다(시드는 `["O", "X"]`).
- `AVAILABLE`과 `COMPLETED`(다시 풀기) 레슨만 조회할 수 있다. `LOCKED` 레슨은 `403`(`code`: `LESSON_LOCKED`), 없는 레슨은 `404`(`code`: `LESSON_NOT_FOUND`)이다.
- 토큰의 아이가 없으면 `401`(`code`: `UNAUTHORIZED`), 보호자·관리자 토큰이면 `403`(`code`: `FORBIDDEN`)이다.

**아이 훈련 레슨 완료**

아이가 레슨의 모든 문제를 맞히면 프론트엔드가 한 번 호출한다. 처음에 틀린 문제 id 목록을 함께 받아 오답으로 기록하고, 포인트·레벨·다음 단계 해금·배지를 처리한다.

```
POST /api/children/me/training/lessons/2/completion   (아이 토큰)
{"wrongQuestionIds": [5]}
→ 200
{
  "lessonId": 2, "alreadyCompleted": false,
  "pointsEarned": 10, "totalPoints": 25,
  "level": 1, "levelTitle": "새싹 대원", "leveledUp": false,
  "nextLessonId": null,
  "newBadge": null
}
```

- 최초 완료 시 처음에 틀린 문제 수에 따라 포인트를 준다(0개 `15P`, 1개 `10P`, 2개 이상 `8P`). 이미 완료한 레슨을 다시 완료하면 `alreadyCompleted: true`, `pointsEarned: 0`이다.
- 총 포인트(`totalPoints`)는 완료 기록의 포인트를 합해 구하고, 레벨은 30P당 1씩 오른다(`LV.1 새싹 대원`, `LV.2 꼬마 대원`, `LV.3 용감한 대원`, `LV.4 든든한 대원`, `LV.5+ 안전 지킴이`). 같은 값은 `GET /api/children/me`에서도 돌려준다.
- `wrongQuestionIds`는 해당 레슨에 속한 문제 id만 받으며(중복은 제거), 최초 완료와 재완료 모두 오답 횟수를 누적 기록한다. `wrongQuestionIds`가 없거나 `null` 요소가 있거나 다른 레슨의 문제 id가 섞이면 `400`(`code`: `INVALID_INPUT`), 본문이 없거나 JSON 형식이 틀리면(예: 숫자 자리에 문자열) `400`(`code`: `INVALID_REQUEST_BODY`)이다.
- `nextLessonId`는 완료 뒤 해당 섹션에서 다음으로 풀 수 있는(`AVAILABLE`) 레슨 id다. 섹션의 모든 레슨을 마쳤으면 `null`이다.
- `newBadge`는 이번 완료로 새로 받은 배지가 있을 때 `{id, code, name, sectionId}`로 오고, 없으면 `null`이다. 생애 첫 훈련 1개 완료 시 `준비 새싹`(`FIRST_TRAINING`), 각 섹션 레슨 3개 완료 시 재난별 배지(`튼튼 거북이`, `우산 지킴이`, `불조심 소방관`, `더위 지킴이`)를 1회 지급한다.
- `LOCKED` 레슨은 `403`(`code`: `LESSON_LOCKED`), 없는 레슨은 `404`(`code`: `LESSON_NOT_FOUND`), 토큰의 아이가 없으면 `401`(`code`: `UNAUTHORIZED`), 보호자·관리자 토큰이면 `403`(`code`: `FORBIDDEN`)이다.

**아이 배지 목록 조회**

아이가 모은 배지와 앞으로 모을 배지 전체(5종)를 진행도와 함께 조회한다.

```
GET /api/children/me/badges   (아이 토큰)
→ 200
[
  {
    "id": 1, "code": "FIRST_TRAINING", "name": "준비 새싹",
    "sectionId": null, "sectionCode": null,
    "requiredLessonCount": 1, "currentLessonCount": 1,
    "earned": true, "earnedAt": "2026-11-25T07:50:00.123456Z"
  },
  {
    "id": 2, "code": "EARTHQUAKE_MASTER", "name": "튼튼 거북이",
    "sectionId": 1, "sectionCode": "EARTHQUAKE",
    "requiredLessonCount": 3, "currentLessonCount": 1,
    "earned": false, "earnedAt": null
  }
]
```

- 전체 배지 5종을 `id` 순서대로 돌려주며, 미획득 배지는 `earned: false`, `earnedAt: null`이다.
- `currentLessonCount`는 해당 배지 조건에 대해 완료한 레슨 수이며, 진행 바 표시를 위해 `requiredLessonCount`를 넘지 않는다.
- 토큰의 아이가 없으면 `401`(`code`: `UNAUTHORIZED`), 보호자·관리자 토큰이면 `403`(`code`: `FORBIDDEN`)이다.

보호자는 내 아이의 배지를 같은 형식으로 본다.

```
GET /api/guardians/me/children/{childId}/badges   (보호자 토큰)
→ 200  아이용 GET /api/children/me/badges 와 같은 형식, 같은 값
```

- 내 아이가 아니거나 없는 아이면 둘 다 `404`(`code`: `CHILD_NOT_FOUND`)다. 남의 아이 id가 있는지 알려 주지 않는다.
- 토큰이 없거나 토큰의 보호자가 없으면 `401`(`code`: `UNAUTHORIZED`), 아이·관리자 토큰이면 `403`(`code`: `FORBIDDEN`)이다.

**우리 동네 대피소**

아이 지역의 지진 옥외대피소(운동장, 공원)를 이름 순서대로 조회한다.

```
GET /api/children/me/shelters   (아이 토큰)
→ 200
[
  {"id": 46, "name": "강북고등학교", "address": "대구광역시 북구 ...",
   "latitude": 35.94..., "longitude": 128.55..., "type": "운동장"},
  ...
]
```

- 지금은 시연 지역인 `대구광역시 북구`(63곳)에만 데이터가 있다. 다른 지역이나 지역이 없는 아이는 빈 배열이다. 데이터 출처와 고른 기준은 [data/shelters/README.md](../data/shelters/README.md)에 있다.
- 아이 위치는 받지 않는다. 거리 계산과 가까운 순 정렬은 프론트엔드가 기기 안에서 한다.
- `id`는 초기 데이터(`R__seed_shelters.sql`)를 고치면 바뀔 수 있다. 저장해 두고 쓰지 않는다.
- 토큰의 아이가 없으면 `401`(`code`: `UNAUTHORIZED`), 보호자·관리자 토큰이면 `403`(`code`: `FORBIDDEN`)이다.

보호자는 내 아이 동네의 대피소를 같은 형식으로 본다.

```
GET /api/guardians/me/children/{childId}/shelters   (보호자 토큰)
→ 200  아이용 GET /api/children/me/shelters 와 같은 형식, 같은 값
```

- 아이마다 그 아이의 지역 기준이다. 지역이 없거나 데이터가 없는 지역의 아이는 빈 배열이다.
- 내 아이가 아니거나 없는 아이면 둘 다 `404`(`code`: `CHILD_NOT_FOUND`)다. 남의 아이 id가 있는지 알려 주지 않는다.
- 토큰이 없거나 토큰의 보호자가 없으면 `401`(`code`: `UNAUTHORIZED`), 아이·관리자 토큰이면 `403`(`code`: `FORBIDDEN`)이다.

**또또에게 질문하기**

아이 질문에 행동요령 원문을 근거로 또또가 답한다. 아무것도 저장하지 않는다.

```
POST /api/children/me/qa   (아이 토큰)
{"question": "지진이 나면 어떻게 해요?"}
→ 200
{"answer": "...", "grounded": true,
 "sources": [{"title": "지진 국민행동요령", "fileName": "earthquake.md",
              "sourceUrl": "https://...", "quotes": ["원문 그대로의 문장"]}]}
```

- `question`은 앞뒤 공백을 지운 뒤 1자에서 200자다.
- 근거를 찾지 못하거나 검증을 통과하지 못하면 `200`에 `grounded: false`, 고정 안내 문장(`answer`), 빈 `sources`(`[]`)를 돌려준다. 이것은 오류가 아니다. 프론트엔드는 `grounded`로 분기한다.
- `quotes`는 검색된 공식 원문 그대로의 문장이다. 한 번에 최대 3개, 한 개당 120자 이하이고, 같은 출처는 최대 2개다. 아이가 쓴 글이 아니라 공식 문서의 문장이므로 UI 문구 규칙(중간점과 em-dash 금지)에서 예외다.
- 오류는 빈 질문이나 200자 초과가 `400`(`INVALID_INPUT`), 깨진 JSON이 `400`(`INVALID_REQUEST_BODY`), 토큰이 없거나 토큰의 아이가 없으면 `401`(`UNAUTHORIZED`), 보호자나 관리자 토큰이면 `403`(`FORBIDDEN`), 검색이나 생성이 실패하면 `502`(`QA_ANSWER_FAILED`), 생성기가 없으면 `503`(`QA_UNAVAILABLE`)이다.
- 근거와 맞지 않는 답은 Q&A 전용 Guardrail(`QA_GUARDRAIL_ID`가 있을 때)이 막아 근거 없음(`200`, `grounded: false`)으로 답한다. 검사를 못 하면 `502`(`QA_ANSWER_FAILED`)다. 답 모델이 안전 이유로 답을 거절한 경우에도 `502`가 아니라 근거 없음(`200`, `grounded: false`)으로 답한다.
- 질문, 답, 인용은 로그에 남기지 않는다. 생성에 몇 초 걸릴 수 있다.
- Q&A 근거는 `AI_RETRIEVAL_PROVIDER` 검색기를 쓴다. 기본값(`fake`)이면 지진 고정 근거만 있어서 다른 재난 질문은 근거 없음이 된다.

**프론트엔드에서 지킬 것**

- `/api/auth/**`(가입, 로그인)에는 토큰을 붙이지 않는다. 잘못되거나 만료된 토큰이 붙어 있으면 열린 주소라도 `401`(`UNAUTHORIZED`)이 난다.
- `UNAUTHORIZED`를 받으면 저장한 토큰을 지우고 로그인 화면으로 보낸다. `INVALID_CREDENTIALS`, `INVALID_LINK_CODE`는 입력을 다시 받는다.
- `FORBIDDEN`은 다른 역할의 화면으로 잘못 들어간 경우다. 토큰을 지우지 않는다.

### 보호자 아이 상태 조회

보호자는 최근 알림마다 내 아이들이 어떻게 응답했는지 한 번에 받는다.

```
GET /api/guardians/me/alerts       (보호자 토큰)
→ 200
[
  {
    "id": 3, "disasterType": "지진", "emergencyStep": "긴급재난",
    "issuedAt": "2026-11-25T03:10:00Z", "originalMessage": "[행정안전부] ...",
    "children": [
      {"childId": 10, "childName": "김아이",
       "reply": {"alertId": 3, "status": "HELP", "location": {"latitude": 35.8858, "longitude": 128.5828, "accuracyMeters": 25.0},
                 "respondedAt": "2026-11-25T03:12:45.123456Z"},
       "remindCount": 0, "noResponseSince": null, "lastRemindedAt": null},
      {"childId": 11, "childName": "이아이", "reply": null,
       "remindCount": 2, "noResponseSince": "2026-11-25T03:13:00.123456Z", "lastRemindedAt": "2026-11-25T03:16:00.123456Z"}
    ]
  }
]
```

- 최근 7일 안에 아이 등록 이후로 발송된 알림 중, 내 아이 가운데 한 명이라도 지역이 맞는 알림을 최신순으로 최대 20건 돌려준다.
- `children`에는 그 알림 지역에 맞고 알림 발송 시각 이전에 등록된 내 아이만 아이 id 오름차순으로 담긴다. 지역이 없는 아이와 알림 발송 뒤에 등록된 아이는 빠진다.
- `reply`는 아이가 알림에 남긴 응답이다(아이의 `PUT` 응답과 같은 모양). 아직 응답하지 않았으면 `null`이다.
- `remindCount`는 재알림 횟수, `noResponseSince`는 처음 응답 없음으로 올라간 시각(첫 재알림 시각), `lastRemindedAt`은 마지막 재알림 시각이다. 한 번만 재알림했으면 `noResponseSince`와 `lastRemindedAt`이 같다. 재알림 전이거나 재알림 대상 줄이 없는 아이는 `0`, `null`, `null`이다. 아이가 응답한 뒤에도 그때까지의 값은 그대로 나온다.
- 아이 상태 판정: `reply`가 있으면 응답, `reply`가 `null`이고 `noResponseSince`가 있으면 응답 없음, 둘 다 `null`이면 응답 전이다.
- 아이가 없거나 해당하는 알림이 없으면 빈 배열이다.
- 토큰이 없거나 토큰의 보호자가 없으면 `401`(`code`: `UNAUTHORIZED`), 아이 토큰이면 `403`(`code`: `FORBIDDEN`)이다.

### 보호자 실시간 갱신 스트림

재난 알림이 새로 생기거나, 아이가 응답을 보내거나 바꾸거나, 응답이 없어 재알림하면 그 아이의 보호자에게만 SSE(Server-Sent Events)로 알려준다.

```
GET /api/guardians/me/events
Authorization: Bearer {보호자 토큰}
Accept: text/event-stream
→ 200 Content-Type: text/event-stream

event:connected
data:{}

:ping

event:alert-received
data:{"alertId":3,"disasterType":"지진","issuedAt":"2026-11-25T03:10:00Z","childIds":[10,11]}

event:reply-changed
data:{"alertId":3,"childId":10,"status":"HELP","location":{"latitude":35.8858,"longitude":128.5828,"accuracyMeters":25.0},"respondedAt":"2026-11-25T03:12:45.123456Z","statusChanged":true}

event:no-response
data:{"alertId":3,"childId":11,"remindCount":1,"maxRemindCount":2,"remindedAt":"2026-11-25T03:20:00.123456Z","last":false}
```

- 연결 순서: 스트림을 먼저 연다. `connected`를 받으면 그다음에 `GET /api/guardians/me/alerts`로 초기 상태를 조회한다. 스트림이 먼저 열려 있어야 조회와 연결 사이에 온 응답을 놓치지 않는다.
- `alert-received`는 재난 알림이 새로 생겼을 때 대상 아이의 보호자에게 한 번 온다. 대상은 재알림 대상과 같다(알림 지역에 맞고 지역이 있는 아이). 한 보호자의 아이 여럿이 대상이면 `childIds`에 모두 들어간다(아이 id 순). 같은 일련번호로 다시 들어온 재난문자에는 오지 않는다. 쉬운 말과 원문은 담기지 않으니, 받으면 `GET /api/guardians/me/alerts`를 다시 불러 화면을 채운다.
- `reply-changed`는 아이가 처음 응답했거나 값이 바뀔 때만 온다. 같은 값을 다시 보내면 오지 않는다. `location`은 `SAFE`면 `null`이다.
- `statusChanged`는 처음 응답했거나 `SAFE`와 `HELP` 사이가 바뀌었을 때 `true`다. `HELP`의 위치만 바뀌면 `false`이니 화면의 위치만 갱신한다.
- 조회 응답과 이벤트가 엇갈릴 수 있으니, 같은 (알림, 아이)에 대해 `respondedAt`이 더 늦은 쪽을 남긴다. 문자열이 아니라 날짜와 시각으로 파싱해서 비교한다(소수 자릿수가 달라질 수 있다).
- `no-response`는 재알림 회차가 될 때까지 아이가 응답하지 않았을 때 온다. 위치와 이름은 담기지 않는다. `last`가 `true`면 마지막 회차다. 같은 아이에 `reply`가 있으면 응답을 우선한다. 응답 없음은 `GET /api/guardians/me/alerts`의 `noResponseSince`로도 알 수 있다.
- `connected`가 항상 첫 이벤트다. 연결 직후 놓친 응답은 `connected` 뒤에 부르는 `GET /api/guardians/me/alerts`가 채운다.
- 15초마다 `:ping` 줄이 온다. `:`로 시작하는 줄은 연결 유지용 주석이니 무시한다.
- 서버는 연결을 30분 뒤에 끝낸다. 끊기면 다시 연결하고, `connected`를 받으면 초기 조회를 다시 부른다. 놓친 이벤트를 다시 보내 주지는 않는다(`id:`, `Last-Event-ID` 없음).
- `EventSource`는 `Authorization` 헤더를 붙일 수 없어서 쓰지 않는다. `fetch`로 `Authorization: Bearer ...`와 `Accept: text/event-stream` 헤더를 붙여 응답 본문 스트림을 읽는다. 쿼리 문자열로 토큰을 받지 않는다.
- 토큰이 없거나 잘못되면 `401`(`UNAUTHORIZED`), 아이 토큰이면 `403`(`FORBIDDEN`)이다. `401`이면 재연결을 멈추고 로그인 화면으로 보낸다.
- 같은 보호자가 탭을 여러 개 열면 모두 받는다. 서버 한 대의 메모리에 연결을 두므로 서버를 여러 대로 늘리면 다시 설계해야 한다.
- Swagger의 Try it out은 스트림이 끝나지 않아 쓸 수 없다. `curl -N`으로 확인한다.

### Web Push 알림

앱 화면이 닫혀 있어도 아이와 보호자 기기에 재난 알림, 아이 응답, 무응답 재알림을 Web Push로 보낸다.

```
GET /api/push/public-key              (아이 또는 보호자 토큰)
→ 200 {"publicKey": "BEl6..."}

PUT /api/push/subscriptions           (아이 또는 보호자 토큰)
{"endpoint": "https://fcm.googleapis.com/fcm/send/...",
 "keys": {"p256dh": "...", "auth": "..."}}
→ 204

DELETE /api/push/subscriptions        (아이 또는 보호자 토큰)
{"endpoint": "https://fcm.googleapis.com/fcm/send/..."}
→ 204
```

- 아이 토큰과 보호자 토큰으로 부를 수 있고, 관리자 토큰은 `403`(`FORBIDDEN`), 토큰이 없거나 잘못되면 `401`(`UNAUTHORIZED`)이다.
- 서버에 VAPID 키가 설정되지 않았으면 `GET /api/push/public-key`는 `503`(`PUSH_UNAVAILABLE`)이다. 구독 저장·삭제와 앱의 다른 기능은 키가 없어도 그대로 동작한다.
- 한 사용자가 여러 기기를 등록할 수 있고, 같은 `endpoint`로 다시 등록하면 주인과 키(`p256dh`, `auth`)를 덮어쓴다. 로그인할 때마다 `PUT`으로 주인을 맞추고, 로그아웃할 때 `DELETE`로 지운다.
- `endpoint`는 `https://` 주소만 허용한다. 키는 브라우저가 준 Base64URL 값 그대로 보낸다. `p256dh`가 65바이트(`0x04`로 시작), `auth`가 16바이트가 아니면 `400`(`INVALID_INPUT`)이다. `DELETE`는 현재 토큰의 주인이 소유한 구독만 지우며, 이미 없거나 다른 사용자의 구독이어도 `204`를 돌려준다.
- 푸시 서버가 `404` 또는 `410`을 돌려주면 만료된 구독으로 보고 DB에서 지운다. 그 밖의 실패는 로그만 남기고 넘어가며 알림 저장, 응답 저장, 재알림, SSE에 영향을 주지 않는다.

**푸시 본문 형식**

잠금 화면에 보일 수 있으므로 재난문자 원문과 위치 정보는 본문에 넣지 않는다. 서비스 워커는 `title`과 `body`로 알림을 띄우고, 알림을 누르면 `url`로 앱을 연다. `type`은 보호자 SSE 이벤트 이름과 같다. `childId`는 아이별로 보내는 보호자 푸시(`reply-changed`, `no-response`)에만 있고, 다른 푸시에는 키 자체가 없다. 아이가 둘 이상인 보호자의 알림이 서로 덮어써지지 않게 서비스 워커가 알림 tag 에 쓴다.

```json
{
  "type": "alert-received",
  "alertId": 12,
  "title": "재난 알림이 왔어요",
  "body": "눌러서 할 일을 확인해요.",
  "url": "/child"
}
```

```json
{
  "type": "reply-changed",
  "alertId": 12,
  "childId": 7,
  "title": "아이가 응답했어요",
  "body": "김아이가 \"도와줘요\"를 눌렀어요.",
  "url": "/guardian"
}
```

| 때 | 받는 사람 | `type` | `url` | `childId` | `title` / `body` | `Urgency` |
|---|---|---|---|---|---|---|
| 새 재난 알림 | 대상 아이 | `alert-received` | `/child` | 없음 | `재난 알림이 왔어요` / `눌러서 할 일을 확인해요.` | `high` |
| 새 재난 알림 | 대상 아이의 보호자 (보호자마다 1번) | `alert-received` | `/guardian` | 없음 (여러 아이를 묶어 보냄) | `재난 알림이 갔어요` / `{아이 이름}에게 재난 알림이 갔어요.` (2명 이상이면 `{첫째} 외 {N}명에게 ...`) | `high` |
| 아이 응답 (`statusChanged == true`만) | 그 아이의 보호자 | `reply-changed` | `/guardian` | 응답한 아이 | `아이가 응답했어요` / `{아이 이름}이(가) "괜찮아요"/"도와줘요"를 눌렀어요.` | `HELP`는 `high`, `SAFE`는 `normal` |
| 재알림 (회차마다) | 그 아이 | `no-response` | `/child` | 없음 | `아직 대답하지 않았어요` / `괜찮은지 알려 줘요.` | `high` |
| 재알림 (회차마다) | 그 아이의 보호자 | `no-response` | `/guardian` | 응답하지 않은 아이 | `아이가 아직 응답하지 않았어요` / `{아이 이름}이(가) 아직 응답하지 않았어요.` | `high` |

- 대상은 알림 생성 시 지역이 맞는 아이(`alert_reminder` 대상)와 그 보호자다. 같은 일련번호로 다시 들어온 재난문자에는 보내지 않는다.
- 아이가 `HELP`에서 위치만 다시 보낸 경우(`statusChanged == false`)에는 푸시를 보내지 않는다.

**VAPID 키 설정**

- 키 만들기: `npx web-push generate-vapid-keys`
- 로컬은 `.env`의 `VAPID_PUBLIC_KEY`, `VAPID_PRIVATE_KEY`, `VAPID_SUBJECT`(`mailto:` 또는 `https://`)에 넣는다. 셋 다 비우면 푸시 발송만 꺼진 채 서버가 뜬다.
- 배포 서버는 Parameter Store `/dodam/backend/VAPID_PUBLIC_KEY`(String), `/dodam/backend/VAPID_PRIVATE_KEY`(SecureString), `/dodam/backend/VAPID_SUBJECT`(String)에 등록한 뒤 서비스를 재시작한다.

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
4. 응답에 값을 더해야 하면 예외에서 `getProperties()`를 덮어쓴다. 돌려준 값이 ProblemDetail에 그대로 들어간다. (예: `training/InvalidQuestionException`의 `rejections`)

요청 객체나 예외 메시지(`e.getMessage()`)를 로그로 남길 때는 비밀번호 같은 입력값이 들어가지 않는지 확인한다.

## AWS SDK 설정과 로컬 자격 증명

AWS 호출에는 코드에 액세스 키를 넣지 않고 AWS SDK 기본 자격 증명 체인(`DefaultCredentialsProvider`)을 쓴다. 로컬은 `aws login`, 배포 서버(EC2)는 인스턴스 역할을 사용한다. `software.amazon.awssdk:signin` 런타임 모듈을 포함해 AWS SDK v2(2.59.7)가 `aws login` 세션을 읽는다.

Bedrock 클라이언트는 Knowledge Bases 검색(`Retrieve`)용 `BedrockAgentRuntimeClient` 하나만 둔다. 생성 모델은 아래 [OpenAI 호환 API 설정](#openai-호환-api-설정)으로 부른다. ([#35](https://github.com/knu-aws-team2/backend/issues/35))

### 로컬 설정 방법

1. AWS CLI 2.32.0 이상을 설치한다.
2. `aws login`을 실행하고 브라우저에서 팀 AWS 계정의 콘솔 로그인 정보로 로그인한다.
3. `aws sts get-caller-identity`로 로그인 상태를 확인한다.
4. CLI 가 임시 자격 증명을 알아서 갱신한다. 로그인 세션이 끝나 만료되면 `aws login`을 다시 실행한다.
5. 필요하면 `.env`에 `AWS_REGION=ap-southeast-2`, `AWS_BEDROCK_ENABLED=true`, `AI_RETRIEVAL_PROVIDER=bedrock`, `KNOWLEDGE_BASE_ID=<지식 베이스 ID>`를 넣는다.

### 환경변수

| 환경변수 | 설정 | 기본값 | 설명 |
|---|---|---|---|
| `AWS_REGION` | `aws.region` | 없음 | 공통 AWS 리전(시드니는 `ap-southeast-2`). 비우면 `~/.aws/config` 기본 리전이나 EC2 메타데이터 등 AWS SDK 기본 리전 체인을 따른다. |
| `AI_RETRIEVAL_PROVIDER` | `ai.retrieval.provider` | (비어 있음) | 근거 검색기(훈련 문제, Q&A). 비워 두면 `AWS_BEDROCK_ENABLED=true`일 때 `bedrock`, 아니면 `fake`다. 적으면 그 값이 항상 이긴다. 그래서 Bedrock을 켜고 `fake`를 적으면 일부러 `fake`를 쓴다. 값은 `bedrock`, `fake` 중 하나이고, `memory`는 지웠고 오타면 서버가 뜨지 않는다. `bedrock`은 `AWS_BEDROCK_ENABLED=true`와 `KNOWLEDGE_BASE_ID`가 필요하다. |
| `AWS_BEDROCK_ENABLED` | `aws.bedrock.enabled` | `false` | `true`면 Knowledge Bases 검색용 `BedrockAgentRuntimeClient` 빈을 등록한다. 켰는데 `KNOWLEDGE_BASE_ID`나 리전을 찾을 수 없으면 서버가 뜨지 않는다. |
| `KNOWLEDGE_BASE_ID` | `aws.bedrock.knowledge-base-id` | 없음 | 검색(`Retrieve`)에 쓰는 지식 베이스 ID. 서버는 `infra/ai.yaml`이 만든 Parameter Store `/dodam/backend/KNOWLEDGE_BASE_ID`를 같은 이름의 환경변수로 받는다. 기능마다 따로 받지 않고 `AwsBedrockProperties.knowledgeBaseId()`를 쓴다. |
| `EASY_MESSAGE_GUARDRAIL_ID` | `aws.bedrock.guardrails.easy-message.id` | 없음 | 쉬운 말 변환 결과를 검사하는 Guardrail ID. 비어 있으면 그 검사를 건너뛴다. 옛 이름 `GUARDRAIL_ID`도 읽고, 둘 다 있으면 새 이름이 이긴다. 검사는 `AWS_BEDROCK_ENABLED=true`일 때만 하고, 꺼져 있는데 ID가 있으면 서버가 뜰 때 경고를 남긴다. Parameter Store `/dodam/backend/EASY_MESSAGE_GUARDRAIL_ID`. 기준은 [infra/README.md](../infra/README.md#guardrail-기준). |
| `EASY_MESSAGE_GUARDRAIL_VERSION` | `aws.bedrock.guardrails.easy-message.version` | 없음 | 쉬운 말 변환 검사에 쓰는 Guardrail 버전. ID가 있으면 꼭 필요하다. 옛 이름 `GUARDRAIL_VERSION`도 읽는다. Parameter Store `/dodam/backend/EASY_MESSAGE_GUARDRAIL_VERSION`. |
| `QA_GUARDRAIL_ID` | `aws.bedrock.guardrails.qa.id` | 없음 | Q&A 답을 검사하는 Guardrail ID. 비어 있으면 그 검사를 건너뛴다. Parameter Store `/dodam/backend/QA_GUARDRAIL_ID`. |
| `QA_GUARDRAIL_VERSION` | `aws.bedrock.guardrails.qa.version` | 없음 | Q&A 검사에 쓰는 Guardrail 버전. ID가 있으면 꼭 필요하다. Parameter Store `/dodam/backend/QA_GUARDRAIL_VERSION`. |
| `AWS_BEDROCK_ATTEMPT_TIMEOUT` | `aws.bedrock.attempt-timeout` | `10s` | HTTP 요청 한 번의 제한 시간(`apiCallAttemptTimeout`). 0보다 커야 한다. |
| `AWS_BEDROCK_TOTAL_TIMEOUT` | `aws.bedrock.total-timeout` | `25s` | 재시도까지 포함한 전체 제한 시간(`apiCallTimeout`). `attempt-timeout` 이상이어야 하고, 크게 잡을수록 재시도가 들어갈 시간이 남는다. |

Bedrock 검색 품질은 수동 테스트로 확인한다. 실제 Knowledge Base를 호출하므로 `KNOWLEDGE_BASE_ID`를 셸에 두고(`AWS_REGION`은 없으면 `ap-southeast-2`) `gradlew.bat test --tests "*.BedrockRetrievalManualTest"`로 따로 돌린다. `KNOWLEDGE_BASE_ID`가 없으면 건너뛴다.

## Vertex AI 설정

생성 모델은 Google Cloud Vertex AI로 부른다. 연결(프로젝트, 위치, 키, 시간 제한)은 공통 `ai.vertex.*`이고, 모델과 추론 수준은 기능별 설정이다. 기능별 모델은 [#35](https://github.com/knu-aws-team2/backend/issues/35) 결정을 따른다.

| 기능 | 모델 | 추론 수준 | 설정 |
|---|---|---|---|
| 쉬운 말 변환 | `gemini-3.5-flash-lite` | minimal | `ai.easy-message.*` |
| Q&A (#38) | `gemini-3.5-flash-lite` | minimal | 각 이슈에서 추가 |
| 문제 생성 (#44) | `gemini-4-hydrogen` | low | `ai.quiz.*` |

| 환경변수 | 설정 | 기본값 | 설명 |
|---|---|---|---|
| `AI_PROVIDER` | `ai.provider` | `vertex` | `vertex`, `gemini`, `fake` 중 하나. |
| `AI_VERTEX_PROJECT_ID` | `ai.vertex.project-id` | `dodam-515810` | Vertex AI를 쓰는 Google Cloud 프로젝트 ID. |
| `AI_VERTEX_LOCATION` | `ai.vertex.location` | `global` | 모델을 부르는 위치. Gemini 4는 `global`에서만 된다. |
| `AI_VERTEX_CREDENTIALS_BASE64` | `ai.vertex.credentials-base64` | 없음 | 서비스 계정 키 JSON의 Base64. 비어 있으면 서버는 뜨고 변환은 실패해 기본 문장이 나간다. 깨진 값이면 서버가 뜨지 않는다. |
| `AI_EASY_MESSAGE_MODEL` | `ai.easy-message.model` | `gemini-3.5-flash-lite` | 쉬운 말 변환 모델. |
| `AI_EASY_MESSAGE_THINKING_LEVEL` | `ai.easy-message.thinking-level` | `minimal` | 모델마다 받는 값이 다르다. 예: `gemini-3.8-flash`는 `minimal`을 받지 않는다. |
| `AI_QUIZ_MODEL` | `ai.quiz.model` | `gemini-4-hydrogen` | 훈련 문제 후보 생성 모델. |
| `AI_QUIZ_THINKING_LEVEL` | `ai.quiz.thinking-level` | `low` | 훈련 문제 후보 생성의 추론 수준. |
| `AI_QUIZ_MAX_PER_TYPE` | `ai.quiz.max-per-type` | `4` | 한 번에 요청할 수 있는 유형별 최대 문제 수. |
| `AI_QUIZ_MAX_TOTAL_QUESTIONS` | `ai.quiz.max-total-questions` | `6` | 한 번에 요청할 수 있는 전체 최대 문제 수. |
| `AI_QA_MODEL` | `ai.qa.model` | `gemini-3.5-flash-lite` | 아이 질문 답변(Q&A) 모델. |
| `AI_QA_THINKING_LEVEL` | `ai.qa.thinking-level` | `minimal` | Q&A 추론 수준. 모델마다 받는 값이 다르다. |
| `AI_QA_MIN_SCORE` | `ai.qa.min-score` | `0.5` | 이 점수 미만 근거 조각은 답에 쓰지 않는다. 0 이상 1 이하. Bedrock KB에서 잰 값(#86)이다. 재난 질문의 1위 점수는 0.68~0.93(엘리베이터 0.93, 연기 0.83, 비 0.68, 더위 0.72, 밖으로 나가도 되나 0.92)이었다. 상관없는 질문도 0.62~0.99(급식 0.62, 숙제 0.64, 공룡 0.88, 좋아하는 색 0.99)가 나와 점수로는 가르지 못한다. 상관없는 질문은 답 모델의 근거 판단과 Q&A Guardrail 근거 검사가 거른다. |

### 로컬에서 키 넣기

서비스 계정 키 JSON 파일을 받아 레포 밖에 두고, Base64 한 줄로 바꿔 `.env`의 `AI_VERTEX_CREDENTIALS_BASE64`에 넣는다.

```
# Git Bash
base64 -w0 <키 파일 경로>
```

```
# PowerShell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("<키 파일 경로>"))
```

JSON을 그대로 넣지 않는다. 키 안의 줄바꿈 때문에 `.env`와 배포 스크립트(`deploy/run.sh`, 한 줄씩 읽는다)에서 깨진다. 키 파일은 커밋하지 않는다.

## OpenAI 호환 API 설정

생성 모델은 OpenAI 호환 API(OpenRouter, Vercel AI Gateway, Bedrock Mantle 등)로 부른다. 공통 설정은 주소, 키, 타임아웃만 정하고, 모델 ID와 추론 수준은 쓰는 기능이 요청 본문에 넣는다. 켜면 `openAiCompatibleRestClient` 빈이 생기고, 쓰는 쪽은 `@Qualifier(OpenAiCompatibleClientConfig.REST_CLIENT_BEAN)`으로 주입받는다. 요청마다 `Authorization: Bearer <키>`가 붙는다.

| 환경변수 | 설정 | 기본값 | 설명 |
|---|---|---|---|
| `AI_OPENAI_COMPATIBLE_ENABLED` | `ai.openai-compatible.enabled` | `false` | `true`면 클라이언트 빈을 등록한다. 켰는데 주소나 키가 없으면 서버가 뜨지 않는다. |
| `AI_OPENAI_COMPATIBLE_BASE_URL` | `ai.openai-compatible.base-url` | 없음 | `/chat/completions` 앞까지의 주소. 예: `https://openrouter.ai/api/v1`, `https://ai-gateway.vercel.sh/v1` |
| `AI_OPENAI_COMPATIBLE_API_KEY` | `ai.openai-compatible.api-key` | 없음 | API 키. 로그와 `toString`에는 가려서 찍힌다. |
| `AI_OPENAI_COMPATIBLE_CONNECT_TIMEOUT` | `ai.openai-compatible.connect-timeout` | `5s` | 연결 제한 시간. 0보다 커야 한다. |
| `AI_OPENAI_COMPATIBLE_READ_TIMEOUT` | `ai.openai-compatible.read-timeout` | `30s` | 응답 대기 제한 시간. 0보다 커야 한다. |

Bedrock Mantle을 쓸 때 키 환경변수 이름으로 `AWS_BEARER_TOKEN_BEDROCK`은 쓰지 않는다. AWS SDK가 그 이름을 읽으면 다른 Bedrock 클라이언트도 인스턴스 역할 대신 그 키로 부른다.

### 테스트와 CI

Knowledge Bases 검색 클라이언트와 OpenAI 호환 클라이언트는 기본값이 꺼져(`false`) 있어서 AWS 자격 증명, 리전, API 키 없이 `gradlew build`가 통과한다.

테스트를 돌릴 때는 셸에 `AWS_BEDROCK_ENABLED`, `AI_RETRIEVAL_PROVIDER`나 `AI_OPENAI_COMPATIBLE_ENABLED`를 `export`하지 않는다. OS 환경변수는 설정에 바로 묶여 테스트 설정보다 우선하므로, 클라이언트가 켜져서 `contextLoads`가 실패한다. `.env`에 넣은 값은 `application.yml`의 `${...}` 자리만 채우고 테스트 설정이 우선하므로 괜찮다.

## 재난문자 수집

EventBridge Scheduler가 수집 Lambda를 실행한다. 주기는 Scheduler 설정을 따르고, 배포된 스택의 일정은 기본으로 꺼져 있다([infra/README.md](../infra/README.md#수집-스택-dodam-collector)). Lambda는 재난문자 API에서 최근 문자를 가져와 문자마다 SQS 메시지 1개로 넣는다. Spring Boot는 SQS에서 메시지를 받아 모의 재난문자 API(`POST /api/mock/disaster-messages`)와 같은 `DisasterAlertService.receive`로 넘긴다.

```
EventBridge Scheduler → Lambda(lambda/collector.py) → SQS → Spring Boot(alert/SqsDisasterMessagePoller) → DisasterAlertService
```

같은 문자가 여러 번 들어와도 괜찮다. Lambda는 어디까지 보냈는지 기억하지 않고 매번 최근 60분 치를 다시 보낸다. 중복은 Spring Boot가 일련번호(`serial_number` UNIQUE)로 거른다.

### 메시지 형식

SQS 메시지 본문은 JSON이고, 필드는 `alert/DisasterMessage`와 1:1로 같다.

```json
{
  "serialNumber": "218001",
  "message": "[행정안전부] 대구 북구 지진 발생. 낙하물로부터 몸 보호에 유의 바랍니다.",
  "regionName": "대구광역시 북구",
  "emergencyStep": "긴급재난",
  "disasterType": "지진",
  "issuedAt": "2026-11-20T10:15:00+09:00"
}
```

| 필드 | API 응답 필드 | 형식 |
|---|---|---|
| `serialNumber` | `SN` | 문자열. API는 숫자로 주지만 모의 문자(`MOCK-...`)와 같은 컬럼을 쓰므로 문자열로 보낸다. 50자 이하. |
| `message` | `MSG_CN` | 문자열 |
| `regionName` | `RCPTN_RGN_NM` | 문자열. 여러 지역은 쉼표로 구분 |
| `emergencyStep` | `EMRG_STEP_NM` | 문자열. 20자 이하 |
| `disasterType` | `DST_SE_NM` | 문자열. 30자 이하. API 값이 비어 있으면 Lambda가 본문으로 채운다: `mm/h`가 있으면 `호우`, `cm/h`가 있으면 `대설`, 둘 다 없으면 `기타`. 기상청이 직접 보낸 강한 비·눈 문자가 `DST_SE_NM` 없이 온다. |
| `issuedAt` | `CRT_DT` | ISO-8601에 시간대를 붙인 값. API 값에 시간대가 없어서 한국 시간(`+09:00`)으로 본다. |

모든 필드가 필수다. Spring Boot는 JSON 형식이 틀리거나 필수값이 없는 메시지를 로그만 남기고 지운다. 로그에는 메시지 id와 필드 이름만 남기고 본문은 남기지 않는다. 저장 중 오류가 나면 메시지를 지우지 않고, SQS가 가시성 제한 시간 뒤에 다시 준다.

### 수집 Lambda

| 항목 | 값 |
|---|---|
| 코드 | `lambda/collector.py` 파일 하나. 표준 라이브러리와 boto3(Lambda 런타임에 있음)만 써서 따로 설치할 패키지가 없다. 배포하는 코드는 `collector.py`만 든 zip이고, `lambda/`에서 `python -m tools.build_collector_zip`으로 만든다. ([infra/README.md](../infra/README.md#수집-스택-dodam-collector)) |
| 핸들러 | `collector.lambda_handler` |
| 런타임 | `python3.13` |
| 권한 | 보낼 큐에 `sqs:SendMessage` (`SendMessageBatch`도 이 권한을 쓴다). 재생 모드는 샘플 객체에 `s3:GetObject`도 |

Python은 3.13으로 정했다. Lambda가 Amazon Linux 2023 기반으로 지원하는 버전이고 지원 종료 예정일(2029-06-30)이 3.14와 같다. 로컬 테스트도 3.13으로 돌려서 실행 환경과 버전을 맞췄다. 로컬에는 3.13을 설치해 쓴다. ([Lambda 런타임 목록](https://docs.aws.amazon.com/lambda/latest/dg/lambda-runtimes.html))

환경변수는 Lambda 설정에 넣는다. 코드와 커밋에 넣지 않는다.

| 이름 | 필수 | 설명 |
|---|---|---|
| `SOURCE` | 아니요 | `api` 또는 `replay`. 기본 `api`. 다른 값이면 실행하지 않는다. |
| `SAFETYDATA_SERVICE_KEY` | api 모드만 | 재난문자 API 서비스키 |
| `DISASTER_SQS_QUEUE_URL` | 예 | 보낼 SQS 큐 URL |
| `LOOKBACK_MINUTES` | 아니요 | 지금부터 몇 분 전까지 생성된 문자를 보낼지. 기본 60. API에 문자가 약 10분 늦게 올라와서 여유를 두었다. |
| `REPLAY_S3_BUCKET` | replay 모드만 | 샘플이 든 S3 버킷 |
| `REPLAY_S3_KEY` | 아니요 | 샘플 객체 키. 기본 `replay/disaster-messages.json`. |
| `REPLAY_COUNT` | 아니요 | 한 번에 재생할 문자 수. 기본 1. 1 이상의 정수여야 한다. |

### 재생 모드

시드니 리전에서는 재난문자 API에 연결되지 않는다. ([docs ARCHITECTURE의 리전](https://github.com/knu-aws-team2/docs/blob/main/ARCHITECTURE.md#리전)) 그래서 `SOURCE=replay`로 두면 Lambda가 API 대신 S3에 올려 둔 문자 샘플(JSON 배열, API 응답의 `body` 항목과 같은 형식)을 읽어 보낸다.

- 실행한 분을 씨앗으로 샘플 중 `REPLAY_COUNT`건을 무작위로 고른다. 같은 분에는 같은 문자가 골라진다.
- 일련번호는 `REPLAY-<원본 SN>-<yyyyMMddHHmm>`으로 바꾸고, `issuedAt`은 실행 시각으로 한다. 본문과 지역은 원문 그대로 보낸다.
- 같은 분에 두 번 실행하면 두 번째는 일련번호가 같아서 Spring Boot가 거른다. 분이 바뀌면 새 문자로 받는다.

#### 샘플 만들기

`lambda/tools/make_replay_samples.py`가 실제 API에서 지난 문자를 받아 샘플 JSON을 만든다. API가 한국 IP만 받아서 한국에 있는 내 컴퓨터에서 돌린다. `lambda/tools/`는 배포 zip에 넣지 않는다.

```bash
export SAFETYDATA_SERVICE_KEY=...   # 서비스키는 환경변수로만 준다
cd lambda
python -m tools.make_replay_samples            # --since YYYYMMDD, --out 경로, --max-pages 30
```

결과는 기본으로 `data/disaster-messages/replay-samples.json`에 쓴다. 고르는 규칙은 다음과 같다.

- 카드가 있는 7종(지진, 호우, 홍수, 태풍, 산사태, 화재, 폭염)은 종류마다 최대 4건
- 재난 종류가 비어 있고 본문으로 호우로 추정되는 문자 2건
- 한파, 대설, 산불은 각 2건
- `대구광역시 북구`가 받는 문자를 먼저 고르고, 그다음 최신순
- 훈련, `TEST`가 든 문자와 `기타` 종류, 긴급재난과 안전안내가 아닌 단계는 뺀다. 본문이 같은 문자는 하나만 남긴다.
- 본문에 `해제`가 든 해제 안내는 뺀다. 태풍은 본문에 `태풍`이 있어야 고른다. 원본 재난 종류가 태풍인데 본문은 한파 안내인 문자가 있었다.

결과 파일을 열어 내용을 검토한 뒤 커밋한다. 배포할 때 S3의 `replay/disaster-messages.json`으로 올린다.

### Spring Boot SQS 수신

기본은 꺼져 있다. 그래서 로컬과 테스트는 AWS 없이 뜬다. 배포 서버에서만 환경변수로 켠다.

| 환경변수 | 설정 | 기본값 | 설명 |
|---|---|---|---|
| `DISASTER_SQS_ENABLED` | `disaster-message.sqs.enabled` | `false` | `true`면 서버가 뜰 때 수신을 시작한다. |
| `DISASTER_SQS_QUEUE_URL` | `disaster-message.sqs.queue-url` | 없음 | 켤 때 없으면 서버가 뜨지 않는다. |
| `AWS_REGION` | `disaster-message.sqs.region` | 없음 | 비우면 AWS SDK가 리전을 알아서 찾는다. (EC2 메타데이터 등) |

자격 증명은 AWS SDK 기본 방식으로 찾는다. EC2에서는 인스턴스 역할에 큐의 `sqs:ReceiveMessage`, `sqs:DeleteMessage` 권한을 준다. 이 권한은 `dodam-collector` 스택이 붙인다([infra/README.md](../infra/README.md#수집-스택-dodam-collector)).

배포 서버는 Parameter Store에 `DISASTER_SQS_ENABLED=true`와 `DISASTER_SQS_QUEUE_URL`(`dodam-collector` 스택 출력의 `DisasterQueueUrl`)을 넣고 서비스를 재시작하면 수신을 시작한다. 수신을 켜도 큐에 넣는 쪽(수집 Lambda)이 돌지 않으면 알림은 생기지 않는다. 수집 일정은 기본으로 꺼져 있고, 켜고 끈 기록은 [#94](https://github.com/knu-aws-team2/ddori-backend/issues/94)에 남긴다.

SQS 연동은 Spring Cloud AWS 대신 AWS SDK v2(`software.amazon.awssdk:sqs`)로 직접 한다. Spring Cloud AWS 4.x의 [호환 표](https://github.com/awspring/spring-cloud-aws#compatibility-with-spring-project-versions)에 Spring Boot 4.0.x까지만 있고 이 프로젝트의 4.1.2는 없다. 큐 하나를 롱 폴링으로 읽는 일이라 SDK로도 코드가 짧다.

### 로컬 테스트

- Lambda: `lambda` 폴더에서 테스트를 돌린다. 실제 API와 AWS는 부르지 않는다.

  ```
  cd lambda
  python -m venv .venv
  .venv/bin/pip install -r requirements-dev.txt      # Windows: .venv\Scripts\pip install -r requirements-dev.txt
  .venv/bin/python -m pytest                          # Windows: .venv\Scripts\python -m pytest
  ```

- Spring Boot 수신: `gradlew build`에 메시지 변환과 서비스 호출 테스트(`SqsDisasterMessageHandlerTest`, `SqsDisasterMessagePollerTest`)가 들어 있다. AWS 없이 돈다.
- 알림이 만들어지는 흐름은 SQS 없이 모의 재난문자 API로 확인한다. 관리자로 로그인한 토큰을 붙여 부른다. SQS 수신도 같은 서비스 메서드를 부른다.

## 무응답 재알림

알림을 받은 아이가 응답하지 않으면 일정한 간격으로 알림을 다시 띄우고, 보호자에게 "응답 없음"을 알린다.

- 새 알림이 저장되면 그 지역의 아이마다 재알림 대상 줄을 만들고, 커밋된 뒤 회차마다 타이머를 건다. 회차는 1부터 `REMINDER_MAX_COUNT`까지다.
- 타이머가 울리면 아직 응답하지 않은 아이만 `remindCount`와 `lastRemindedAt`이 올라가고, 처음 울릴 때 `noResponseSince`가 채워진다. 응답한 아이는 건드리지 않는다.
- 보호자 SSE 스트림에는 `no-response` 이벤트가, 아이 알림 조회에는 `remindCount`와 `lastRemindedAt`이 나온다. 보호자 아이 상태 조회에는 `remindCount`, `noResponseSince`, `lastRemindedAt`이 나온다.
- 같은 회차를 두 번 받아도 한 번만 처리한다.

| 환경변수 | 기본값 | 설명 |
|---|---|---|
| `REMINDER_TIMER` | `local` | `local`은 서버 안에서 타이머를 돌리고, `eventbridge`는 EventBridge Scheduler와 SQS를 쓴다. |
| `REMINDER_FIRST_DELAY` | `3m` | 알림이 만들어진 뒤 첫 재알림까지의 시간 |
| `REMINDER_INTERVAL` | `3m` | 재알림 사이의 간격 |
| `REMINDER_MAX_COUNT` | `2` | 재알림 최대 횟수. 1 이상이어야 한다. |
| `REMINDER_QUEUE_URL` | 없음 | 타이머 큐 URL. `eventbridge`일 때 필요하다. |
| `REMINDER_QUEUE_ARN` | 없음 | 타이머 큐 ARN. `eventbridge`일 때 필요하다. |
| `REMINDER_SCHEDULER_ROLE_ARN` | 없음 | Scheduler가 큐에 보낼 때 맡는 역할 ARN. `eventbridge`일 때 필요하다. |

`eventbridge`인데 큐 URL, 큐 ARN, 역할 ARN 중 하나라도 비어 있으면 서버가 뜨지 않는다.

**로컬:** 기본값 `local`이라 AWS 없이 동작한다. 타이머는 서버 메모리에 있어서 재시작하면 사라진다. 간격을 바꿔 보려면 `.env`에 `REMINDER_FIRST_DELAY=1m`, `REMINDER_INTERVAL=1m`처럼 넣는다.

**배포 서버:** `eventbridge` 타이머로 돈다(2026-11-26, [#97](https://github.com/knu-aws-team2/ddori-backend/issues/97)). 일정이 서버 밖(EventBridge Scheduler)에 있어서 배포나 재시작으로 서버가 내려가도 기다리던 재알림이 사라지지 않는다. Parameter Store `/dodam/backend/`에 `REMINDER_TIMER=eventbridge`와 큐 URL, 큐 ARN, 역할 ARN이 들어 있다. 큐와 역할은 `dodam-reminder` 스택이 만들고, 값은 그 스택의 출력에서 가져온다. 순서는 [infra/README.md의 재알림 스택](../infra/README.md#재알림-스택-dodam-reminder)에 있다. 간격은 기본 3분이고 바꾸려면 `REMINDER_FIRST_DELAY`와 `REMINDER_INTERVAL`을 Parameter Store에 넣고 서비스를 재시작한다. 1분보다 짧게 넣어도 빨라지지 않는다. 일정은 지금보다 1분 뒤보다 이르게 잡지 않아서, 짧게 잡으면 회차들이 한꺼번에 몰리기 때문이다.

## 배포 서버

`main`에 머지되고 CI가 통과하면 GitHub Actions(`.github/workflows/deploy.yml`)가 EC2에 자동으로 배포한다. 구성 이유는 [docs ADR 0010](https://github.com/knu-aws-team2/docs/blob/main/decisions/0010-backend-deployment.md), AWS 리소스는 [infra/README.md](../infra/README.md)에 있다.

| 항목 | 값 |
|---|---|
| 주소 | https://d26wvag35pe5uj.cloudfront.net (CloudFront → EC2) |
| 상태 확인 | `GET /actuator/health` → `{"status":"UP"}`. 로그인 없이 열리고 세부 내용은 보이지 않는다. |
| 실행 | systemd 서비스 `dodam-backend`, 사용자 `dodam`, Java 힙 최대 512MB |

### 배포 흐름

1. CI가 통과하면 Deploy 워크플로가 같은 커밋으로 jar를 빌드하고 `deploy/run.sh`와 묶는다.
2. GitHub OIDC로 AWS 배포 역할을 맡는다. GitHub에 AWS 키를 두지 않는다.
3. 묶은 파일을 S3 배포 버킷의 `releases/<커밋>.tar.gz`로 올린다.
4. SSM 문서 `dodam-deploy-backend`를 EC2에 실행한다. 서버가 파일을 받아 `/opt/dodam/releases/<커밋>`에 풀고, `/opt/dodam/current`를 새 버전으로 바꾸고, 재시작한다.
5. 서버가 `localhost:8080/actuator/health`가 `UP`이 될 때까지 최대 3분 기다린다. 실패하면 이전 버전으로 되돌리고 워크플로가 실패로 끝난다. Actions 로그에 서버 로그 마지막 60줄이 나온다.
6. 워크플로가 CloudFront 주소로 health를 한 번 더 확인한다.

- 배포가 동시에 두 개 돌지 않는다. 앞 배포가 끝날 때까지 다음 배포가 기다린다.
- 같은 `main` 커밋을 다시 배포하려면 Actions → Deploy → Run workflow에서 `main`을 골라 실행한다. 다른 브랜치에서는 AWS 역할을 맡을 수 없어서 실패한다.
- 서버 쪽 배포 절차는 `infra/deploy.yaml`의 SSM 문서 안에 있다. 이 파일을 고쳐도 `main` 머지로는 바뀌지 않고, 스택을 다시 배포해야 바뀐다. 이유는 [infra/README.md · 배포 스택](../infra/README.md#배포-스택-dodam-deploy)에 있다.

### 서버 설정 값

배포 서버는 `.env`를 쓰지 않는다. 서비스가 시작될 때마다 `deploy/run.sh`가 아래 값을 읽어 환경 변수로 넘긴다. 값은 파일에 쓰지 않는다.

| 환경 변수 | 저장 위치 |
|---|---|
| `DB_URL` | Parameter Store `/dodam/backend/DB_URL` (String). `dodam-db` 스택이 만든다. |
| `DB_USERNAME`, `DB_PASSWORD` | RDS가 관리하는 Secrets Manager 비밀 |
| `JWT_SECRET` | Parameter Store `/dodam/backend/JWT_SECRET` (SecureString) |
| `GEMINI_API_KEY` | Parameter Store `/dodam/backend/GEMINI_API_KEY` (SecureString). `AI_PROVIDER=gemini`일 때만 쓴다. |
| `AI_VERTEX_CREDENTIALS_BASE64` | Parameter Store `/dodam/backend/AI_VERTEX_CREDENTIALS_BASE64` (SecureString) |
| `ADMIN_LOGIN_ID` | Parameter Store `/dodam/backend/ADMIN_LOGIN_ID` (String) |
| `ADMIN_PASSWORD` | Parameter Store `/dodam/backend/ADMIN_PASSWORD` (SecureString) |
| `AI_PROVIDER` | Parameter Store `/dodam/backend/AI_PROVIDER` (String). `vertex`로 바꾸면 Vertex AI를 쓴다. 키를 먼저 넣고 바꾼다. |
| `GEMINI_MODEL` | Parameter Store `/dodam/backend/GEMINI_MODEL` (String). `AI_PROVIDER=gemini`일 때만 쓴다. 배포 서버는 `gemini-3.5-flash-lite`를 쓴다. 새로 만든 키로는 기본값 `gemini-2.5-flash`를 쓸 수 없다(404). |
| `REMINDER_*` | Parameter Store `/dodam/backend/REMINDER_*` (String). 값과 순서는 위 [무응답 재알림](#무응답-재알림)과 [infra/README.md의 재알림 스택](../infra/README.md#재알림-스택-dodam-reminder)에 있다. |
| `DISASTER_SQS_*` | Parameter Store `/dodam/backend/DISASTER_SQS_ENABLED`, `/dodam/backend/DISASTER_SQS_QUEUE_URL` (String). 값 설명은 위 [Spring Boot SQS 수신](#spring-boot-sqs-수신)에 있다. |
| `AWS_BEDROCK_*` | Parameter Store `/dodam/backend/AWS_BEDROCK_*` (String). 값 설명은 위 [AWS SDK 설정과 로컬 자격 증명](#aws-sdk-설정과-로컬-자격-증명)에 있다. `AWS_REGION`은 systemd 유닛이 `ap-southeast-2`로 주입한다. |
| `AI_OPENAI_COMPATIBLE_*` | Parameter Store `/dodam/backend/AI_OPENAI_COMPATIBLE_*`. `AI_OPENAI_COMPATIBLE_API_KEY`는 `SecureString`, 나머지는 `String`. 값 설명은 위 [OpenAI 호환 API 설정](#openai-호환-api-설정)에 있다. |
| `VAPID_*` | Parameter Store `/dodam/backend/VAPID_PUBLIC_KEY`(String), `/dodam/backend/VAPID_PRIVATE_KEY`(SecureString), `/dodam/backend/VAPID_SUBJECT`(String). 셋 다 없으면 Web Push만 꺼진다. 값 설명은 위 [Web Push 알림](#web-push-알림)에 있다. |
| `VOICE_PROVIDER` | Parameter Store `/dodam/backend/VOICE_PROVIDER` (String). `none`(기본, 음성 API가 503), `fake`, `polly`. `polly`는 `dodam-voice` 스택을 만든 뒤에 켠다. 값 설명은 위 [음성 읽기](#음성-읽기)에 있다. |
| `POLLY_VOICE_ID`, `POLLY_ENGINE` | Parameter Store `/dodam/backend/POLLY_VOICE_ID`, `/dodam/backend/POLLY_ENGINE` (String). 기본 `Seoyeon`, `generative`. 안 넣어도 된다. |

`/dodam/backend/` 아래 파라미터 이름이 그대로 환경 변수 이름이 된다. 이름은 대문자, 숫자, `_`만 쓴다. 비밀 값은 `SecureString`, 아닌 값은 `String`으로 만든다.

비밀 값은 셸 기록에 남지 않게 입력받아 넣는다.

```
# macOS, Linux, WSL
read -rs VALUE                       # 값을 붙여 넣고 Enter. 화면에 보이지 않는다.
aws ssm put-parameter --name /dodam/backend/GEMINI_API_KEY --type SecureString --value "$VALUE" --overwrite
unset VALUE
```

```
# PowerShell
$s = Read-Host -AsSecureString; $v = [Net.NetworkCredential]::new('', $s).Password
aws ssm put-parameter --name /dodam/backend/GEMINI_API_KEY --type SecureString --value $v --overwrite
Remove-Variable s, v
```

Vertex AI 서비스 계정 키는 키 파일에서 바로 Base64로 바꿔 넣는다. 값이 화면에 찍히지 않는다.

```
# Linux, WSL, Git Bash
aws ssm put-parameter --name /dodam/backend/AI_VERTEX_CREDENTIALS_BASE64 --type SecureString --value "$(base64 -w0 <키 파일 경로>)" --overwrite
```

```
# macOS (기본 base64는 줄을 나누지 않는다)
aws ssm put-parameter --name /dodam/backend/AI_VERTEX_CREDENTIALS_BASE64 --type SecureString --value "$(base64 -i <키 파일 경로>)" --overwrite
```

값은 줄바꿈 없는 한 줄이어야 한다. `deploy/run.sh`는 값을 한 줄씩 읽어서 줄바꿈이 있으면 첫 줄만 들어가고, `AI_PROVIDER=vertex`일 때 서버가 뜨지 않는다.

```
# PowerShell
$v = [Convert]::ToBase64String([IO.File]::ReadAllBytes("<키 파일 경로>"))
aws ssm put-parameter --name /dodam/backend/AI_VERTEX_CREDENTIALS_BASE64 --type SecureString --value $v --overwrite
Remove-Variable v
```

값을 바꾼 뒤에는 서비스를 재시작해야 반영된다. 서버에 접속해 `sudo systemctl restart dodam-backend`를 실행하거나, Actions에서 Deploy를 다시 실행한다.

### 서버 접속과 로그

SSH는 열려 있지 않다. Session Manager로 접속한다. 준비는 [infra/README.md · 앱 서버 스택 배포 순서](../infra/README.md#앱-서버-스택-배포-순서)를 본다.

```
aws ssm start-session --target i-0e455f57abde8b30b
```

| 명령 | 하는 일 |
|---|---|
| `sudo journalctl -u dodam-backend -f` | 앱 로그를 실시간으로 본다 |
| `sudo journalctl -u dodam-backend --since "10 min ago"` | 최근 10분 로그 |
| `sudo systemctl status dodam-backend` | 서비스 상태 |
| `sudo systemctl restart dodam-backend` | 재시작. 설정 값을 다시 읽는다. |
| `readlink /opt/dodam/current` | 지금 실행 중인 버전(커밋) |

로그는 서버(journald)에만 있고 CloudWatch Logs로 보내지 않는다.

## 작업 방법

이 레포의 규칙은 [AGENTS.md](../AGENTS.md)에 있다.
