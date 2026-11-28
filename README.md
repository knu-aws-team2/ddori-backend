<div align="center">

<img src="./docs/images/icon.png" width="96" alt="DDORI 아이콘" />

# DDORI Backend

### ⚙️ 재난문자를 받아 쉬운 말로 바꾸고, 아이와 보호자를 잇는 서버

> **"행동요령은 공식 문서에서만, AI의 말은 검사한 뒤에만."**<br/>
> 재난문자 수집, 쉬운 말 변환, 아이 응답과 보호자 실시간 알림, 무응답 재알림,<br/>
> 근거 기반 Q&A와 훈련 문제 생성을 Spring Boot와 AWS 서비스로 처리합니다.

[![Swagger](https://img.shields.io/badge/API-Swagger-85EA2D?style=for-the-badge&logo=swagger&logoColor=black)](https://d26wvag35pe5uj.cloudfront.net/swagger-ui/index.html)
[![AWS](https://img.shields.io/badge/AWS-CloudFormation_9개_스택-FF9900?style=for-the-badge&logo=amazonwebservices&logoColor=white)](infra/README.md)
[![docs](https://img.shields.io/badge/docs-기획과_아키텍처-F28AB2?style=for-the-badge&logo=github&logoColor=white)](https://github.com/knu-aws-team2/ddori-docs)

AWS Career Launchpad 경북대학교 PBL, GenAI 서비스 트랙 2팀, 2026.11

</div>

<!-- 시연 영상: GitHub 웹 편집기에서 DdoriShowcase-github.mp4를 이 자리에 끌어다 놓으면 user-attachments 주소가 생긴다. 그 주소 한 줄로 아래 <p> 블록을 바꾼다. -->
<p align="center">
  <img src="./docs/images/hero.jpg" width="80%" alt="DDORI 로고와 도우미 캐릭터 또또, 리리" />
</p>

---

### 💡 서버가 지키는 원칙

| 원칙 | 어떻게 지키나 |
| --- | --- |
| **근거 밖의 말을 내보내지 않음** | 쉬운 말과 Q&A 답은 Bedrock Guardrails의 근거 검사(`GROUNDING` 0.7)를 통과해야 아이에게 갑니다. 행동 카드와 훈련 문제는 국민행동요령 원문에서만 나옵니다 |
| **모르면 모른다고 답함** | Q&A에서 근거를 찾지 못하거나 검사에 걸리면 지어내지 않고 `grounded: false`로 답합니다. 검사 자체를 못 하면 답을 내보내지 않습니다 |
| **실패해도 알림은 감** | 쉬운 말 변환이 늦거나 실패하면 재난 종류별 기본 문장으로 먼저 알립니다 |
| **같은 문자를 두 번 보내지 않음** | 재난문자 일련번호(`serial_number` UNIQUE)로 중복을 거릅니다. 수집 Lambda는 상태 없이 최근 60분 치를 매번 보내도 됩니다 |
| **위치는 필요할 때만** | 아이 위치는 "도와줘요" 응답에만 붙습니다. 대피소 거리 계산은 기기 안에서 하므로 서버는 아이 위치를 받지 않습니다 |

---

## 목차

<table>
<tr>
<td width="50%" valign="top">

### 📋 서버가 하는 일

- [주요 기능](#주요-기능)
- [재난문자에서 알림까지](#재난문자에서-알림까지)
- [근거 기반 AI](#근거-기반-ai)
- [전체 아키텍처](#전체-아키텍처)
- [기술 스택](#기술-스택)

</td>
<td width="50%" valign="top">

### 🛠 개발 안내

- [시작하기](#시작하기)
- [AWS 리소스와 배포](#aws-리소스와-배포)
- [폴더 구조](#폴더-구조)
- [더 읽을 문서](#더-읽을-문서)
- 🛠 [개발 가이드](docs/DEVELOPMENT.md)

</td>
</tr>
</table>

---

## 주요 기능

<table>
<tr>
<td width="50%" valign="top">

#### 📩 1. 쉬운 말 재난 알림

<img src="./docs/images/alert.jpg" alt="쉬운 말로 바꾼 지진 알림 화면" />

SQS로 받은 재난문자를 저장하고, Amazon Bedrock으로 쉬운 문장과 낱말 풀이를 만든 뒤 Bedrock Guardrails로 검사합니다.
행동 카드를 붙여 아이와 보호자에게 Web Push로 알리고, 아이가 소리로 듣기를 누르면 Amazon Polly 음성을 돌려줍니다.

</td>
<td width="50%" valign="top">

#### 📡 2. 아이 응답과 보호자 실시간 상태

<img src="./docs/images/guardian.jpg" alt="아이의 괜찮아요 응답이 보호자 화면에 바로 반영된 모습" />

아이의 "괜찮아요", "도와줘요"(위치 포함)를 저장하고 보호자에게 SSE로 바로 보냅니다.
응답이 없으면 EventBridge Scheduler 일회성 일정으로 3분 뒤부터 다시 알립니다.

</td>
</tr>
<tr>
<td width="50%" valign="top">

#### 💬 3. 또또에게 묻기 (RAG)

<img src="./docs/images/ask.jpg" alt="엘리베이터 질문에 근거와 함께 답한 화면" />

Bedrock Knowledge Bases에서 국민행동요령 근거를 찾고, Bedrock으로 답을 만들고, Q&A 전용 Guardrail로 검사합니다.
답에는 근거 원문 문장을 그대로 붙입니다.

</td>
<td width="50%" valign="top">

#### 🧪 4. 훈련 문제 생성과 검수

<img src="./docs/images/admin-lesson.jpg" alt="AI가 만든 문제를 근거 원문과 대조해 검수하는 관리자 화면" />

관리자가 주제를 고르면 근거를 찾아 문제 후보를 만듭니다. 근거 문장이 원문 파일에 실제로 있는지 서버가 대조합니다.
관리자가 수락한 4문제만 레슨으로 저장되어 아이에게 보입니다.

</td>
</tr>
</table>

| 그 밖의 기능 | 하는 일 |
| --- | --- |
| 🔐 계정과 연결 | 보호자 가입과 로그인, 아이 등록, 10분짜리 일회용 연결 코드로 아이 로그인. 역할(`GUARDIAN`, `CHILD`, `ADMIN`)별로 경로를 막습니다 |
| 🎓 학습과 보상 | 레슨 진행 상태, 포인트와 레벨(30P당 1레벨), 배지 5종을 계산합니다. 문제 보기 순서는 서버가 섞어 정답 위치가 드러나지 않게 합니다 |
| 🗺️ 대피소 | 아이 지역의 대피소 목록을 돌려줍니다. 시연 지역은 대구 북구(63곳)입니다 |
| 📣 모의 재난문자 | 관리자만 부를 수 있고, SQS 수신과 같은 처리 경로를 탑니다 |

> 엔드포인트별 요청과 응답은 [Swagger](https://d26wvag35pe5uj.cloudfront.net/swagger-ui/index.html)에, 규칙과 오류 코드는 [개발 가이드](docs/DEVELOPMENT.md#인증)에 있습니다.

---

## 재난문자에서 알림까지

```mermaid
flowchart LR
    SCH["⏰ EventBridge Scheduler"] --> L["λ 수집 Lambda<br/>Python"]
    L --> Q["📬 SQS"]
    MOCK["📣 모의 재난문자<br/>관리자"] --> SVC
    Q --> SVC["⚙️ Spring Boot<br/>일련번호로 중복 제거"]
    SVC --> AI["✏️ 쉬운 말 변환<br/>Bedrock, Guardrails"]
    SVC --> P["🔔 Web Push<br/>아이, 보호자"]
    SVC --> T["⏱️ 재알림 일정<br/>EventBridge Scheduler"]
    T -->|"3분 뒤, SQS"| SVC
```

| 단계 | 하는 일 |
| --- | --- |
| **수집** | Scheduler가 Lambda를 실행하고, Lambda가 문자마다 SQS 메시지 1개를 넣습니다. 시드니 리전에서는 재난문자 API에 연결되지 않아 S3에 둔 과거 실제 재난문자를 보내는 재생 모드로 배포했습니다. SQS부터는 실제 수집과 같습니다 |
| **저장** | Spring Boot가 SQS를 롱 폴링으로 읽어 저장합니다. 같은 일련번호는 한 번만 저장합니다 |
| **변환** | 쉬운 문장과 낱말 풀이를 만들고 원문에 비춰 검사합니다. 끝나기 전이나 실패하면 기본 문장을 씁니다 |
| **알림** | 그 지역 아이와 보호자에게 Web Push를 보내고, 아이마다 재알림 일정을 겁니다 |
| **재알림** | 일정이 울렸을 때 아직 응답하지 않은 아이만 재알림하고, 보호자 SSE에 `no-response`를 보냅니다. 일정이 서버 밖에 있어 배포나 재시작에도 사라지지 않습니다 |

> 메시지 형식, 재생 모드, 로컬 테스트는 [개발 가이드의 재난문자 수집](docs/DEVELOPMENT.md#재난문자-수집)에 있습니다.

---

## 근거 기반 AI

생성, 근거 검색, 출력 검사를 모두 Amazon Bedrock으로 처리합니다. 근거 문서는 국민행동요령 7종(지진, 호우, 홍수, 태풍, 산사태, 화재, 폭염)입니다.

```mermaid
flowchart LR
    Q["❓ 엘리베이터 타도 돼?"] --> R["🔎 근거 검색<br/>Bedrock Knowledge Bases"]
    R --> G["✍️ 답 생성<br/>Amazon Bedrock"]
    G --> V{"🛡️ 근거 검사<br/>Bedrock Guardrails"}
    V -->|"통과"| A["✅ 쉬운 말 답<br/>근거 원문 문장 첨부"]
    V -->|"근거 없음, 차단"| N["➖ 모른다고 답함<br/>grounded: false"]
    classDef ok fill:#e7f6ec,stroke:#2e7d32,color:#1b4332
    classDef none fill:#f1f3f5,stroke:#868e96,color:#343a40
    class A ok
    class N none
```

| 기능 | 생성 | 근거 | 검사 |
| --- | --- | --- | --- |
| **쉬운 말 변환** | Amazon Bedrock | 원래 재난문자 | Guardrail `dodam-easy-message` |
| **또또에게 묻기** | Amazon Bedrock | Knowledge Bases `Retrieve` | 앱 근거 선택기, Guardrail `dodam-qa` |
| **훈련 문제 생성** | Amazon Bedrock | Knowledge Bases `Retrieve` | 형식 검사, 근거 문장 원문 대조, 관리자 검수 |

> Guardrails는 `ApplyGuardrail`로 생성 결과를 원문이나 근거 문단에 비춰 검사하고(`GROUNDING` 0.7), 유해 표현을 막습니다. 기준은 [infra/README.md](infra/README.md#guardrail-기준)에 있습니다.

---

## 전체 아키텍처

<p align="center">
  <img src="./docs/images/architecture.png" alt="DDORI 전체 아키텍처" width="100%" />
</p>

CloudFront가 화면(S3)과 API(EC2)를 같은 주소로 묶고, EC2와 RDS는 VPC 안에 있습니다. 재난문자 수집과 무응답 재알림은 EventBridge Scheduler, Lambda, SQS로 분리하고, 생성형 AI 기능은 Bedrock, Knowledge Bases, Polly로 구성합니다.

| 구성 | 실행 위치 | 하는 일 |
| --- | --- | --- |
| **Spring Boot** | EC2 (`t4g.small`, 시드니 리전) | API, 응답 저장, 쉬운 말 변환, Q&A, 문제 생성, 보호자 SSE, Web Push |
| **수집 Lambda** (`lambda/`) | AWS Lambda | 재난문자 수집, 재생 모드 |
| **PostgreSQL** | RDS (프라이빗 서브넷) | 계정, 알림, 응답, 재알림, 문제 은행, 학습 기록, 배지, 대피소 |
| **CloudFormation** (`infra/`) | AWS CLI로 배포 | 위의 모든 AWS 리소스 |

---

## 기술 스택

| 분류 | 기술 | 고른 이유 |
| --- | --- | --- |
| **언어, 프레임워크** | ![Java](https://img.shields.io/badge/Java_21_(Corretto)-007396?style=flat-square&logo=openjdk&logoColor=white) ![Spring Boot](https://img.shields.io/badge/Spring_Boot_4.1-6DB33F?style=flat-square&logo=springboot&logoColor=white) | 보호자 화면 SSE 연결을 서버가 직접 유지하고, API가 Cold Start 없이 응답합니다. 정해진 시간에 도는 일만 Lambda로 뺐습니다([ADR 0001](https://github.com/knu-aws-team2/ddori-docs/blob/main/decisions/0001-backend-runtime.md)) |
| **DB** | ![PostgreSQL](https://img.shields.io/badge/PostgreSQL_17-4169E1?style=flat-square&logo=postgresql&logoColor=white) ![Flyway](https://img.shields.io/badge/Flyway-CC0200?style=flat-square&logo=flyway&logoColor=white) ![JPA](https://img.shields.io/badge/Spring_Data_JPA-6DB33F?style=flat-square&logo=spring&logoColor=white) | 계정, 알림, 응답이 서로 엮인 관계형 데이터입니다([ADR 0003](https://github.com/knu-aws-team2/ddori-docs/blob/main/decisions/0003-database.md)). 테이블은 Flyway로만 바꿉니다 |
| **인증** | ![Spring Security](https://img.shields.io/badge/Spring_Security-6DB33F?style=flat-square&logo=springsecurity&logoColor=white) ![JWT](https://img.shields.io/badge/JWT-000000?style=flat-square&logo=jsonwebtokens&logoColor=white) | 보호자, 아이(연결 코드), 관리자 로그인을 같은 토큰 검증으로 처리합니다 |
| **AWS SDK** | ![SQS](https://img.shields.io/badge/SQS-E7157B?style=flat-square&logo=amazonsqs&logoColor=white) ![EventBridge](https://img.shields.io/badge/EventBridge_Scheduler-E7157B?style=flat-square&logo=amazonwebservices&logoColor=white) ![Bedrock](https://img.shields.io/badge/Bedrock_LLM,_KB,_Guardrails-01A88D?style=flat-square&logo=amazonwebservices&logoColor=white) ![Polly](https://img.shields.io/badge/Polly-01A88D?style=flat-square&logo=amazonwebservices&logoColor=white) | Spring Cloud AWS가 Spring Boot 4.1을 아직 지원하지 않아 AWS SDK v2를 직접 씁니다 |
| **알림** | ![Web Push](https://img.shields.io/badge/Web_Push_(VAPID)-4285F4?style=flat-square&logo=googlechrome&logoColor=white) ![SSE](https://img.shields.io/badge/SSE-6DB33F?style=flat-square&logo=spring&logoColor=white) | 앱 스토어 없는 PWA라 Web Push를 씁니다([ADR 0006](https://github.com/knu-aws-team2/ddori-docs/blob/main/decisions/0006-client-pwa.md)). 보호자 화면은 새 의존성 없는 `SseEmitter`로 밉니다 |
| **수집** | ![Python](https://img.shields.io/badge/Python_3.13-3776AB?style=flat-square&logo=python&logoColor=white) ![Lambda](https://img.shields.io/badge/Lambda-FF9900?style=flat-square&logo=awslambda&logoColor=white) | 정해진 시간에 짧게 도는 일이라 서버와 분리했습니다. 서버가 멈춰도 SQS가 메시지를 보관합니다 |
| **IaC, 배포** | ![CloudFormation](https://img.shields.io/badge/CloudFormation-E7157B?style=flat-square&logo=amazonwebservices&logoColor=white) ![GitHub Actions](https://img.shields.io/badge/GitHub_Actions-2088FF?style=flat-square&logo=githubactions&logoColor=white) ![SSM](https://img.shields.io/badge/Systems_Manager-E7157B?style=flat-square&logo=amazonwebservices&logoColor=white) | 추가 도구 없이 AWS CLI로 배포하고 지울 수 있습니다([ADR 0009](https://github.com/knu-aws-team2/ddori-docs/blob/main/decisions/0009-iac-cloudformation.md)) |
| **테스트** | ![JUnit](https://img.shields.io/badge/JUnit-25A162?style=flat-square&logo=junit5&logoColor=white) ![Testcontainers](https://img.shields.io/badge/Testcontainers-2496ED?style=flat-square&logo=docker&logoColor=white) ![pytest](https://img.shields.io/badge/pytest-0A9EDC?style=flat-square&logo=pytest&logoColor=white) | 실제 PostgreSQL 컨테이너로 테스트하고, 외부 AI와 AWS 호출은 가짜 구현으로 바꿉니다 |

---

## 시작하기

Amazon Corretto 21과 Docker가 필요합니다.

```bash
cp .env.example .env       # JWT_SECRET 은 꼭 채운다: openssl rand -base64 32
docker compose up -d       # 로컬 PostgreSQL
./gradlew bootRun          # http://localhost:8080
```

| 주소 | 내용 |
| --- | --- |
| http://localhost:8080/swagger-ui/index.html | Swagger |
| http://localhost:8080/actuator/health | 상태 확인 |

> [!NOTE]
> - AWS와 AI 설정을 비워 두어도 서버는 뜹니다. 근거 검색은 고정 근거(`fake`)를, 음성은 꺼진 상태(`none`)를, 재알림 타이머는 서버 메모리(`local`)를 씁니다.
> - 실제 기능을 켜는 환경변수(Bedrock, Polly, SQS, VAPID, 관리자 계정)는 [개발 가이드](docs/DEVELOPMENT.md#aws-sdk-설정과-로컬-자격-증명)에 있습니다. 실제 값이 든 `.env`는 커밋하지 않습니다.

```bash
./gradlew build                          # Spring 테스트 포함 빌드 (Docker 필요)
cd lambda && pip install -r requirements-dev.txt && pytest   # Lambda와 템플릿 테스트
```

---

## AWS 리소스와 배포

리소스는 모두 `infra/`의 CloudFormation 템플릿으로 만들었습니다. 리전은 시드니(`ap-southeast-2`)입니다.

| 스택 | 만드는 것 |
| --- | --- |
| `dodam-network` | VPC, 퍼블릭과 프라이빗 서브넷, 보안 그룹 |
| `dodam-app` | EC2, Elastic IP, CloudFront |
| `dodam-db` | RDS for PostgreSQL, Secrets Manager 비밀 |
| `dodam-collector` | 수집 Lambda, EventBridge Scheduler, 재난문자 SQS, 재생 샘플 S3 |
| `dodam-reminder` | 재알림 타이머 SQS와 DLQ, Scheduler 역할 |
| `dodam-ai` | 관리형 Knowledge Base, 행동요령 문서 S3, Guardrail 2개 |
| `dodam-voice` | Polly 권한 |
| `dodam-deploy` | 배포 버킷, GitHub OIDC, 배포 역할, SSM 배포 문서 |
| `dodam-artifacts` | Lambda 코드 버킷 |

```mermaid
flowchart LR
    M["🔀 main에 머지"] --> C["✅ CI<br/>gradle build, pytest"]
    C --> D["📦 jar 빌드<br/>S3 배포 버킷"]
    D --> S["🛰️ SSM 문서 실행<br/>EC2에서 교체, 재시작"]
    S --> H{"💓 health UP?"}
    H -->|"예"| OK["✅ 배포 완료<br/>CloudFront로 다시 확인"]
    H -->|"3분 안에 아니오"| RB["↩️ 이전 버전으로 되돌림"]
```

GitHub에는 AWS 키를 두지 않고 OIDC로 배포 역할을 맡습니다. 서버에는 SSH 대신 Session Manager로 접속합니다.

> 스택 배포 순서와 설정은 [infra/README.md](infra/README.md)에, 배포 흐름과 서버 설정 값은 [개발 가이드의 배포 서버](docs/DEVELOPMENT.md#배포-서버)에 있습니다.

---

## 폴더 구조

```text
src/main/java/com/knuawsteam2/backend/
├── account/     # 보호자, 아이, 관리자 계정과 로그인, 연결 코드
├── alert/       # 재난문자 수신, 쉬운 말 변환, 행동 카드, 아이 응답, 재알림, 음성
├── guardian/    # 보호자 아이 상태 조회, 실시간 스트림(SSE)
├── push/        # Web Push 구독과 발송
├── qa/          # 또또에게 묻기 (근거 검색, 생성, 검사)
├── training/    # 학습 경로, 레슨, 배지, 관리자 문제 생성과 검수
├── shelter/     # 대피소
└── global/      # 보안, 오류 응답, AWS와 AI 설정, 근거 검색기
src/main/resources/db/migration/   # Flyway 마이그레이션
lambda/          # 재난문자 수집 Lambda와 테스트
infra/           # CloudFormation 템플릿 9개
data/            # 국민행동요령 원문, 행동 카드, 대피소, 재생용 재난문자
deploy/          # 서버 배포 스크립트
docs/            # 개발 가이드, README 그림
```

---

## 더 읽을 문서

| 문서 | 내용 |
| --- | --- |
| 🛠 [**개발 가이드**](docs/DEVELOPMENT.md) | 개발 환경, 인증, API별 규칙, 에러 응답, AWS와 AI 설정, 재난문자 수집, 재알림, 배포 |
| 📑 [Swagger](https://d26wvag35pe5uj.cloudfront.net/swagger-ui/index.html) | API 명세 |
| ☁️ [infra/README.md](infra/README.md) | CloudFormation 스택, 배포 순서, Guardrail 기준 |
| 📖 [data/action-guides](data/action-guides/README.md) | 국민행동요령 원문과 출처 |
| 🤝 [작업 규칙](AGENTS.md) | 이 레포의 작업 규칙 |
| 📚 [docs 레포](https://github.com/knu-aws-team2/ddori-docs) | 서비스 소개, 기능 명세, 아키텍처, ADR |
