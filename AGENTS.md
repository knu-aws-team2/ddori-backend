# AGENTS.md

backend 레포에서 작업할 때 따르는 규칙이다.

공통 규칙(Git, 커밋, 이슈와 PR 흐름)은 [docs 레포의 AGENTS.md](https://github.com/knu-aws-team2/docs/blob/main/AGENTS.md)를 따른다. 작업 전에 먼저 읽는다. 여기에는 이 레포에만 해당하는 내용을 적는다.

## 레포 구성

- Spring Boot 애플리케이션과 Lambda 코드를 이 레포에서 같이 관리한다.
- Lambda 코드는 `lambda/` 폴더에 Python으로 작성한다.
- AWS 리소스는 `infra/`의 CloudFormation 템플릿으로 만든다. 어떤 리소스를 코드로 만들지는 [docs ADR 0009](https://github.com/knu-aws-team2/docs/blob/main/decisions/0009-iac-cloudformation.md#코드로-만드는-것과-콘솔에-두는-것)를 따르고, 사용법은 [infra/README.md](infra/README.md)에 있다.
- 개발 환경은 [개발 가이드](docs/DEVELOPMENT.md#개발-환경)에 있다. 바꿀 때는 개발 가이드도 같이 고친다.

## 코드 작성

- 패키지는 기능별로 나눈다. (예: `account`, `alert`, `guardian`, `training`, 공통은 `global`)
- Lombok은 쓰되, 엔티티에는 `@Data`를 쓰지 않는다.

## 콘텐츠와 UI 문구

- 훈련 문제·보기·해설과 아이 화면에 노출되는 API 응답 문구는 **아이 기준**으로 쉬운 단어와 짧은 문장으로 작성하고, 모바일 UI(버튼·카드)에 깔끔하게 들어가도록 구성한다.
- UI에 노출되는 문구에는 중간점(`·`)과 em-dash(`—`)를 사용하지 않는다. (원문 인용 필드인 `source_quote`, Q&A `quotes`는 예외)

## 학습

- 기능을 만들면서 따로 공부한 내용이 있으면 PR 본문에 "배운 것"으로 짧게 적는다. 안 써도 된다.
- 내가 설명할 수 있는 코드만 PR로 올린다. AI 도구가 만든 코드도 마찬가지다.
