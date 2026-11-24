# infra

AWS 리소스를 만드는 CloudFormation 템플릿을 둔다. CloudFormation을 고른 이유, 코드로 만들 범위, 템플릿 작성 규칙은 [docs ADR 0009](https://github.com/knu-aws-team2/docs/blob/main/decisions/0009-iac-cloudformation.md)에 있다.

> **CloudFormation**: YAML 파일(템플릿)에 만들 리소스를 적어 두면 AWS가 그대로 만들어 준다. 한 템플릿으로 만든 리소스 묶음을 **스택**이라고 한다. 스택을 지우면 그 스택이 만든 리소스가 함께 지워진다.

## 스택

템플릿을 추가하면 이 표에 한 줄을 더한다.

| 스택 이름 | 템플릿 | 만드는 것 | 이슈 | 상태 |
|---|---|---|---|---|
| `dodam-collector` | `collector.yaml` | 재생 샘플용 S3, 수집 Lambda, EventBridge Scheduler, SQS | [#50](https://github.com/knu-aws-team2/backend/issues/50) | 템플릿 없음 |
| `dodam-ai` | `ai.yaml` | Bedrock Guardrails, Knowledge Base, S3 Vectors, 행동요령 문서용 S3 | [#35](https://github.com/knu-aws-team2/backend/issues/35), [#36](https://github.com/knu-aws-team2/backend/issues/36) | 템플릿 없음 |
| `dodam-network` | `network.yaml` | VPC, 퍼블릭·프라이빗 서브넷, 인터넷 게이트웨이, 보안 그룹(앱, DB) | [#51](https://github.com/knu-aws-team2/backend/issues/51) | 배포됨 (2026-11-24) |
| `dodam-app` | `app.yaml` | EC2(Spring Boot용), Elastic IP, EC2 역할, CloudFront | [#51](https://github.com/knu-aws-team2/backend/issues/51) | 배포됨 (2026-11-24) |

### 앱 서버 스택 배포 순서

`dodam-app`은 `dodam-network`가 내보낸 값(서브넷, 보안 그룹)을 쓰므로 순서대로 만든다. 지울 때는 반대로 `dodam-app`부터 지운다. 구성 이유는 [docs ADR 0010](https://github.com/knu-aws-team2/docs/blob/main/decisions/0010-backend-deployment.md)에 있다.

```
aws cloudformation deploy --template-file infra/network.yaml --stack-name dodam-network --tags project=dodam
aws cloudformation deploy --template-file infra/app.yaml --stack-name dodam-app --capabilities CAPABILITY_IAM --tags project=dodam
aws cloudformation describe-stacks --stack-name dodam-app --query "Stacks[0].Outputs"   # AppUrl, InstanceId 확인
```

- CloudFront는 만들고 지우는 데 각각 수 분 걸린다.
- 서버 접속은 SSH 대신 Session Manager로 한다. 로컬에 [Session Manager 플러그인](https://docs.aws.amazon.com/systems-manager/latest/userguide/session-manager-working-with-install-plugin.html)을 설치한 뒤 `aws ssm start-session --target <InstanceId>`. 콘솔의 EC2 → 인스턴스 → 연결 → Session Manager로도 된다.
- AMI ID는 `app.yaml`에 고정돼 있다. 새 AMI로 바꾸면 EC2가 새로 만들어지므로, 바꿀 때는 `--no-execute-changeset`으로 교체(Replacement) 여부를 먼저 본다.

## 준비

1. AWS CLI 2.32.0 이상을 설치한다. (`aws --version`)
2. `aws login`으로 브라우저 로그인 후 프로젝트를 고른다. 자격 증명은 최대 12시간 유지되고, 만료되면 다시 로그인한다.
3. 리전이 시드니(`ap-southeast-2`)인지 확인한다. 계정에서 다른 리전은 쓸 수 없다.

```
aws sts get-caller-identity          # 로그인 확인
aws configure get region             # ap-southeast-2 가 나와야 한다
```

계정과 로그인 방식은 [docs ARCHITECTURE.md · AWS 계정과 크레딧](https://github.com/knu-aws-team2/docs/blob/main/ARCHITECTURE.md#aws-계정과-크레딧)에 있다.

## 사용법

명령은 레포 루트에서 실행한다. `<이름>`은 위 표의 스택에 맞춰 바꾼다.

### 템플릿 검사

```
aws cloudformation validate-template --template-body file://infra/<이름>.yaml
```

문법만 검사한다. 리소스를 실제로 만들 수 있는지는 배포해야 안다.

### 배포 (만들기와 고치기)

```
aws cloudformation deploy \
  --template-file infra/<이름>.yaml \
  --stack-name dodam-<이름> \
  --tags project=dodam
```

- 처음 실행하면 스택을 만들고, 템플릿을 고친 뒤 다시 실행하면 바뀐 리소스만 고친다.
- 템플릿에 IAM 역할(예: Lambda 실행 역할)이 있으면 `--capabilities CAPABILITY_IAM`을 붙인다. 역할 이름을 `RoleName`으로 직접 정했다면 `CAPABILITY_NAMED_IAM`을 붙인다. 붙이지 않으면 배포가 거부된다.
- 무엇이 바뀌는지 먼저 보려면 `--no-execute-changeset`를 붙인다. 출력에 나오는 `describe-change-set` 명령으로 변경 내용을 보고, `execute-change-set`으로 반영한다.
- 몇 분 걸린다. 빈 SQS 큐 하나짜리 스택도 만들고 지우는 데 각각 1분 반쯤 걸렸다.

### 결과 확인

```
aws cloudformation describe-stacks --stack-name dodam-<이름> --query "Stacks[0].Outputs"
```

큐 URL처럼 Spring 설정에 넣을 값은 템플릿의 `Outputs`로 내보내고 여기서 확인한다.

### 삭제

```
aws cloudformation delete-stack --stack-name dodam-<이름>
aws cloudformation wait stack-delete-complete --stack-name dodam-<이름>
```

- S3 버킷은 비어 있어야 지워진다. 먼저 `aws s3 rm s3://<버킷> --recursive`로 비운다.
- `DeletionPolicy: Retain`을 단 리소스는 스택을 지워도 남는다. 필요 없으면 따로 지운다.

## 지킬 것

- **스택으로 만든 리소스는 콘솔에서 고치지 않는다.** 템플릿을 고쳐 다시 배포한다. 콘솔에서 고치면 템플릿과 실제가 달라지고, 다음 배포 때 덮어써질 수 있다.
- **템플릿의 `Description`, 리소스 이름, 태그 값은 영어로 쓴다.** 한국어는 AWS에 `?`로 저장된다. 설명은 `#` 주석에 한국어로 쓴다.
- **비밀 값은 템플릿에 쓰지 않는다.** DB 비밀번호, API 키 등
- **안 쓰는 스택은 지운다.** 비용 알림(Budgets)은 알림만 보내고 과금을 막지 않는다.

## 확인 중인 것

- **Lambda 코드 업로드:** Lambda 코드는 `aws cloudformation package`로 S3에 올린 뒤 배포한다. 업로드용 버킷은 [#50](https://github.com/knu-aws-team2/backend/issues/50)에서 정한다.
