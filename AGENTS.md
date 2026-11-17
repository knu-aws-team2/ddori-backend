# AGENTS.md

backend 레포에서 작업할 때 따르는 규칙이다.

공통 규칙(Git, 커밋, 이슈와 PR 흐름)은 [docs 레포의 AGENTS.md](https://github.com/knu-aws-team2/docs/blob/main/AGENTS.md)를 따른다. 작업 전에 먼저 읽는다. 여기에는 이 레포에만 해당하는 내용을 적는다.

## 레포 구성

- Spring Boot 애플리케이션과 Lambda 코드를 이 레포에서 같이 관리한다.
- Lambda 코드는 `lambda/` 폴더에 둔다.
- 개발 환경(Spring Boot·Java 버전, 빌드 도구)은 아직 정하지 않았다. 정하면 [README.md](README.md)에 적는다.

## 학습

- 기능을 만들면서 따로 공부한 내용이 있으면 PR 본문에 "배운 것"으로 짧게 적는다. 안 써도 된다.
- 내가 설명할 수 있는 코드만 PR로 올린다. AI 도구가 만든 코드도 마찬가지다.
