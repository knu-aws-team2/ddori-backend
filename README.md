# backend

dodam-safe(가칭) 백엔드 레포다.

서비스 소개, 기능 목록, 기술 결정은 [docs 레포](https://github.com/knu-aws-team2/docs)에 있다.

- 무엇을 만드는지: [FEATURES.md](https://github.com/knu-aws-team2/docs/blob/main/FEATURES.md)
- 왜 이렇게 나눴는지: [ADR 0001](https://github.com/knu-aws-team2/docs/blob/main/decisions/0001-backend-runtime.md)

## 지금 상태

아직 코드가 없다. 개발 환경을 정한 뒤 Spring Boot 프로젝트를 추가한다.

## 구성

| 부분 | 실행 위치 | 하는 일 |
|---|---|---|
| Spring Boot | EC2 | API, 응답 저장, Bedrock·Polly 호출, 보호자 알림 |
| Lambda (`lambda/`) | AWS Lambda | 재난문자 수집 |

## API 명세

Swagger로 제공한다. 주소는 서버를 띄운 뒤 여기에 적는다.

## 작업 방법

이 레포의 규칙은 [AGENTS.md](AGENTS.md)에 있다.
