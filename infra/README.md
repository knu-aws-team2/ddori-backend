# infra

AWS 리소스를 만드는 CloudFormation 템플릿을 둔다. CloudFormation을 고른 이유, 코드로 만들 범위, 템플릿 작성 규칙은 [docs ADR 0009](https://github.com/knu-aws-team2/docs/blob/main/decisions/0009-iac-cloudformation.md)에 있다.

> **CloudFormation**: YAML 파일(템플릿)에 만들 리소스를 적어 두면 AWS가 그대로 만들어 준다. 한 템플릿으로 만든 리소스 묶음을 **스택**이라고 한다. 스택을 지우면 그 스택이 만든 리소스가 함께 지워진다.

## 스택

템플릿을 추가하면 이 표에 한 줄을 더한다.

| 스택 이름 | 템플릿 | 만드는 것 | 이슈 | 상태 |
|---|---|---|---|---|
| `dodam-artifacts` | `artifacts.yaml` | Lambda 코드 zip 버킷 | [#50](https://github.com/knu-aws-team2/backend/issues/50) | 배포됨 (2026-11-24) |
| `dodam-collector` | `collector.yaml` | 재생 샘플용 S3, 수집 Lambda, EventBridge Scheduler, SQS, EC2 역할의 재난문자 큐 수신 권한 | [#50](https://github.com/knu-aws-team2/backend/issues/50), [#94](https://github.com/knu-aws-team2/ddori-backend/issues/94) | 배포됨 (2026-11-24), 큐 수신 권한 추가 (2026-11-26) |
| `dodam-ai` | `ai.yaml` | 관리형 Knowledge Base, 행동요령 문서용 S3, KB 서비스 역할, `/dodam/backend/KNOWLEDGE_BASE_ID` 파라미터, EC2 역할의 `bedrock:Retrieve` 권한, 쉬운 말 변환 Guardrail과 Q&A 답변 Guardrail, 각각의 `/dodam/backend/EASY_MESSAGE_GUARDRAIL_ID`, `EASY_MESSAGE_GUARDRAIL_VERSION`, `QA_GUARDRAIL_ID`, `QA_GUARDRAIL_VERSION` 파라미터, EC2 역할의 `bedrock:ApplyGuardrail` 권한 | [#35](https://github.com/knu-aws-team2/backend/issues/35), [#36](https://github.com/knu-aws-team2/backend/issues/36), [#6](https://github.com/knu-aws-team2/backend/issues/6), [#39](https://github.com/knu-aws-team2/backend/issues/39) | 배포됨 (2026-11-25). Q&A Guardrail과 파라미터 이름 변경은 #35 PR 머지 뒤 배포 |
| `dodam-network` | `network.yaml` | VPC, 퍼블릭·프라이빗 서브넷, 인터넷 게이트웨이, 보안 그룹(앱, DB) | [#51](https://github.com/knu-aws-team2/backend/issues/51) | 배포됨 (2026-11-24) |
| `dodam-app` | `app.yaml` | EC2(Spring Boot용), Elastic IP, EC2 역할, CloudFront | [#51](https://github.com/knu-aws-team2/backend/issues/51) | 배포됨 (2026-11-24) |
| `dodam-db` | `db.yaml` | RDS for PostgreSQL, DB 비밀(Secrets Manager), `/dodam/backend/DB_URL` 파라미터, EC2 역할의 DB 읽기 권한 | [#52](https://github.com/knu-aws-team2/backend/issues/52) | 배포됨 (2026-11-24) |
| `dodam-deploy` | `deploy.yaml` | 배포 파일 버킷, GitHub OIDC 공급자, GitHub Actions 배포 역할, SSM 배포 문서 `dodam-deploy-backend`, EC2 역할의 배포 파일 읽기 권한 | [#53](https://github.com/knu-aws-team2/backend/issues/53) | 배포됨 (2026-11-24) |
| `dodam-reminder` | `reminder.yaml` | 재알림 타이머 SQS 큐와 DLQ, Scheduler 역할, EC2 역할의 일정 만들기와 큐 수신 권한 | [#97](https://github.com/knu-aws-team2/ddori-backend/issues/97) | 배포됨 (2026-11-26) |
| `dodam-voice` | `voice.yaml` | EC2 역할의 Polly 음성 합성 권한 | [#10](https://github.com/knu-aws-team2/ddori-backend/issues/10) | 배포됨 (2026-11-27) |

### 앱 서버 스택 배포 순서

`dodam-app`은 `dodam-network`가 내보낸 값(서브넷, 보안 그룹)을 쓰고, `dodam-db`는 두 스택이 내보낸 값(프라이빗 서브넷, DB 보안 그룹, EC2 역할)을 쓴다. `dodam-deploy`는 `dodam-app`(인스턴스, EC2 역할)과 `dodam-db`(DB 비밀)가 내보낸 값을 쓴다. 그래서 순서대로 만들고, 지울 때는 반대로 `dodam-deploy`부터 지운다. 구성 이유는 [docs ADR 0010](https://github.com/knu-aws-team2/docs/blob/main/decisions/0010-backend-deployment.md)에 있다.

```
aws cloudformation deploy --template-file infra/network.yaml --stack-name dodam-network --tags project=dodam
aws cloudformation deploy --template-file infra/app.yaml --stack-name dodam-app --capabilities CAPABILITY_IAM --tags project=dodam
aws cloudformation describe-stacks --stack-name dodam-app --query "Stacks[0].Outputs"   # AppUrl, InstanceId 확인
aws cloudformation deploy --template-file infra/db.yaml --stack-name dodam-db --capabilities CAPABILITY_IAM --tags project=dodam
aws cloudformation deploy --template-file infra/deploy.yaml --stack-name dodam-deploy --capabilities CAPABILITY_IAM --tags project=dodam
```

- CloudFront는 만들고 지우는 데 각각 수 분 걸린다.
- 서버 접속은 SSH 대신 Session Manager로 한다. 로컬에 [Session Manager 플러그인](https://docs.aws.amazon.com/systems-manager/latest/userguide/session-manager-working-with-install-plugin.html)을 설치한 뒤 `aws ssm start-session --target <InstanceId>`. 콘솔의 EC2 → 인스턴스 → 연결 → Session Manager로도 된다.
- RDS는 만드는 데 10분 안팎 걸린다. 프라이빗 서브넷에 있어서 로컬 PC에서는 접속할 수 없다. EC2에 Session Manager로 접속해서 연결한다.
- DB 비밀번호는 RDS가 만들어 Secrets Manager에 넣는다. 사람이 볼 일은 없고, EC2는 역할 권한으로 읽는다. 비밀 ARN은 `dodam-db` 스택 Outputs의 `DbSecretArn`이다.
- RDS는 이 비밀번호를 기본 7일마다 자동으로 바꾼다. 앱은 시작할 때 읽은 비밀번호를 쓰므로 바뀐 뒤에는 새 DB 연결이 실패한다. 프로젝트 기간이 짧아서 교체 주기를 365일로 늘렸다(2026-11-24, 다음 교체 2027-11-25). 이 설정은 템플릿 밖이라 `dodam-db`를 새로 만들면 7일로 돌아간다. 그때는 아래 명령을 다시 실행한다. `--no-rotate-immediately`를 빼면 비밀번호가 바로 바뀐다. 비밀번호가 바뀌었으면 앱 서비스를 재시작하면 새 비밀번호를 읽는다.

  ```
  aws secretsmanager rotate-secret --secret-id <DbSecretArn> --rotation-rules AutomaticallyAfterDays=365 --no-rotate-immediately
  ```
- `dodam-db`를 지우면 RDS의 마지막 스냅숏이 남는다(`DeletionPolicy: Snapshot`). 스냅숏도 저장 용량만큼 과금되므로 필요 없으면 `aws rds delete-db-snapshot`으로 지운다.
- AMI ID는 `app.yaml`에 고정돼 있다. 새 AMI로 바꾸면 EC2가 새로 만들어지므로, 바꿀 때는 `--no-execute-changeset`으로 교체(Replacement) 여부를 먼저 본다.

## 준비

1. AWS CLI 2.32.0 이상을 설치한다. (`aws --version`)
2. `aws login`으로 브라우저 로그인 후 프로젝트를 고른다. 자격 증명은 최대 12시간 유지되고, 만료되면 다시 로그인한다.
3. 리전이 시드니(`ap-southeast-2`)인지 확인한다. 계정에서 다른 리전은 쓸 수 없다.
4. Windows에서는 PowerShell을 열 때마다 `$env:AWS_CLI_FILE_ENCODING = 'UTF-8'`을 먼저 실행한다. 한국어 Windows의 AWS CLI는 템플릿 파일을 cp949로 읽어서, 한국어 주석이 있으면 `deploy`와 `package`가 `'cp949' codec can't decode`로 실패한다. 계속 쓰려면 사용자 환경변수로 등록한다.

```
aws sts get-caller-identity          # 로그인 확인
aws configure get region             # ap-southeast-2 가 나와야 한다
```

계정과 로그인 방식은 [docs ARCHITECTURE.md · AWS 계정과 크레딧](https://github.com/knu-aws-team2/docs/blob/main/ARCHITECTURE.md#aws-계정과-크레딧)에 있다.

## 사용법

명령은 레포 루트에서 실행한다. `<이름>`은 위 표의 스택에 맞춰 바꾼다. 명령은 한 줄로 적는다. PowerShell은 `\`로 줄을 바꿀 수 없다.

### 템플릿 검사

```
aws cloudformation validate-template --template-body file://infra/<이름>.yaml
```

문법만 검사한다. 리소스를 실제로 만들 수 있는지는 배포해야 안다.

PR마다 CI가 `cfn-lint`로 템플릿 스키마를 검사한다. 로컬에서는 `lambda/`에서 `cfn-lint ../infra/*.yaml`을 실행한다.

### 배포 (만들기와 고치기)

```
aws cloudformation deploy --template-file infra/<이름>.yaml --stack-name dodam-<이름> --tags project=dodam --no-fail-on-empty-changeset
```

- 처음 실행하면 스택을 만들고, 템플릿을 고친 뒤 다시 실행하면 바뀐 리소스만 고친다.
- 바뀐 것이 없으면 `deploy`는 원래 종료 코드 255로 끝난다. `--no-fail-on-empty-changeset`을 붙이면 0으로 끝난다.
- 처음 배포가 실패하면 스택이 `ROLLBACK_COMPLETE`로 남아 같은 이름으로 다시 배포할 수 없다. `aws cloudformation delete-stack --stack-name dodam-<이름>`으로 지운 뒤 `aws cloudformation wait stack-delete-complete --stack-name dodam-<이름>`으로 삭제가 끝나길 기다리고, 1분쯤 더 지나서 다시 배포한다. SQS는 큐를 지우고 60초 안에는 같은 이름으로 다시 만들 수 없다. 원인은 `aws cloudformation describe-stack-events --stack-name dodam-<이름>`의 `ResourceStatusReason`에서 찾는다.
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

## 수집 스택 (dodam-collector)

재생 모드 수집 Lambda를 배포한다. EC2 역할에 큐 권한을 붙이므로 `dodam-app`이 먼저 있어야 한다. `dodam-artifacts`(코드 버킷)를 먼저 만들고, Lambda 코드 zip을 올린 뒤 `dodam-collector`를 배포한다. `<코드버킷>`, `<ReplayBucketName>`, `<DisasterQueueUrl>`은 아래 단계에서 나오는 값으로 바꾼다.

0. 코드 버킷 스택을 배포한다. 한 번만 하면 된다.

   ```
   aws cloudformation deploy --template-file infra/artifacts.yaml --stack-name dodam-artifacts --tags project=dodam --no-fail-on-empty-changeset
   ```

1. 코드 버킷 이름을 조회한다. 이 값이 `<코드버킷>`이다.

   ```
   aws cloudformation describe-stacks --stack-name dodam-artifacts --query "Stacks[0].Outputs[?OutputKey=='ArtifactBucketName'].OutputValue" --output text
   ```

2. Lambda 코드 zip을 만든다. `lambda/`에서 실행하고, `lambda/dist/collector.zip`이 생긴다(git에는 올라가지 않는다). 배포할 때마다 다시 만든다. `collector.py`를 고쳤다면 반드시 다시 만든다. 예전 `lambda/dist/collector.zip`이 남아 있어도 `package`와 `deploy`는 오류 없이 지나가고 Lambda에는 옛 코드가 남는다. 새로 받은 레포에서 이 단계를 건너뛰면 다음 `package`가 파일이 없다는 오류로 실패한다.

   ```
   python -m tools.build_collector_zip
   ```

3. 레포 루트로 돌아와 zip을 코드 버킷에 올리고 업로드 경로가 들어간 템플릿을 만든다. 결과 `infra/collector.packaged.yaml`은 git에 올리지 않는다.

   ```
   aws cloudformation package --template-file infra/collector.yaml --s3-bucket <코드버킷> --s3-prefix collector --output-template-file infra/collector.packaged.yaml
   ```

4. 수집 스택을 배포한다. 일정은 기본으로 꺼진 채 만들어진다. IAM 역할이 있어서 `CAPABILITY_IAM`이 필요하다.

   ```
   aws cloudformation deploy --template-file infra/collector.packaged.yaml --stack-name dodam-collector --capabilities CAPABILITY_IAM --tags project=dodam --no-fail-on-empty-changeset
   ```

5. 출력 값을 조회한다. `<ReplayBucketName>`과 `<DisasterQueueUrl>`이 여기서 나온다.

   ```
   aws cloudformation describe-stacks --stack-name dodam-collector --query "Stacks[0].Outputs[*].[OutputKey,OutputValue]" --output text
   ```

   하나만 뽑을 때는 `--query "Stacks[0].Outputs[?OutputKey=='ReplayBucketName'].OutputValue" --output text`처럼 키를 지정한다. 키는 `DisasterQueueUrl`, `DisasterQueueArn`, `ReplayBucketName`, `CollectorFunctionName`이다.

6. 샘플 파일을 올린다. 샘플은 [README.md](../README.md#샘플-만들기)대로 만들어 커밋해 둔 `data/disaster-messages/replay-samples.json`이다.

   ```
   aws s3 cp data/disaster-messages/replay-samples.json s3://<ReplayBucketName>/replay/disaster-messages.json
   ```

   샘플을 올리기 전에 Lambda를 실행하면 `AccessDenied`가 난다. 실행 역할에 `ListBucket` 권한이 없어서 없는 객체도 404 대신 `AccessDenied`로 돌아온다.

7. 한 번 실행해서 확인한다.

   ```
   aws lambda invoke --function-name dodam-collector lambda/dist/invoke-out.json
   ```

   `lambda/dist/invoke-out.json`에 `{"samples": 35, "sent": 1}`이 나와야 한다. 결과 파일은 Git이 무시하는 `lambda/dist/`에 생긴다. 큐에 메시지가 들어갔는지 본다.

   ```
   aws sqs receive-message --queue-url <DisasterQueueUrl> --wait-time-seconds 10
   ```

   본 뒤에는 큐를 반드시 비운다.

   ```
   aws sqs purge-queue --queue-url <DisasterQueueUrl>
   ```

   큐를 비우는 이유는 Spring이 수신을 켜면 쌓인 메시지가 모두 알림이 되기 때문이다. 메시지는 1시간 보관된다.

### 일정 켜고 끄기

일정을 바꾸기 전에 최신 main에서 2~3번을 먼저 실행해 `infra/collector.packaged.yaml`을 새로 만든다. 이 파일은 Git이 무시하므로 예전 파일이 남아 있으면 Lambda 코드가 옛 버전으로 되돌아간다.

일정은 `ScheduleState`로 정한다. 기본은 `DISABLED`다. 4번 `deploy`에 `--parameter-overrides ScheduleState=ENABLED`를 붙여 켜고, 끌 때는 `ScheduleState=DISABLED`를 명시한다. 파라미터를 빼면 이전 값이 유지되므로 끌 때도 빼지 않는다. 콘솔에서 바꾸지 않는다. 주기는 `ScheduleExpression`(기본 `rate(30 minutes)`)으로 바꾼다. 4번을 `--parameter-overrides` 없이 다시 실행하면 현재 `ScheduleState`가 유지된다.

```
aws cloudformation deploy --template-file infra/collector.packaged.yaml --stack-name dodam-collector --capabilities CAPABILITY_IAM --tags project=dodam --no-fail-on-empty-changeset --parameter-overrides ScheduleState=ENABLED
```

### 삭제

1. 샘플 버킷을 비운다: `aws s3 rm s3://<ReplayBucketName> --recursive`
2. `aws cloudformation delete-stack --stack-name dodam-collector`
3. 코드 버킷을 비운다: `aws s3 rm s3://<코드버킷> --recursive`
4. `aws cloudformation delete-stack --stack-name dodam-artifacts`

큐 URL과 ARN을 Export하므로, 이 값을 가져다 쓰는 스택이 있으면 그 스택을 먼저 지워야 `dodam-collector`가 지워진다. 이 스택은 `dodam-app`의 EC2 역할 이름을 가져다 쓰므로, `dodam-app`보다 먼저 지운다.

### 템플릿 설명

템플릿에는 한국어를 쓸 수 없어서 설정 이유를 여기에 적는다.

- **코드 버킷과 샘플 버킷:** 이름은 CloudFormation이 정해서 계정 간 충돌이 없다. 공개 접근을 막고, 저장 시 암호화하고, ACL 없이 버킷 소유자가 객체를 갖는다. 코드와 샘플은 다시 올리면 되는 파일이라 `DeletionPolicy: Delete`로 스택을 지울 때 같이 지운다.
- **큐 보관 1시간:** 재난문자는 오래되면 쓸모가 없다. Spring이 수신을 켜기 전에 쌓인 메시지가 한꺼번에 알림이 되는 것도 막는다. 처리 실패용 보관 큐(DLQ)는 두지 않는다. 실패한 메시지는 가시성 제한 시간(30초) 뒤에 다시 오고, 1시간이 지나면 사라진다.
- **일정 기본 꺼짐:** `ScheduleState` 기본은 `DISABLED`다. 처음 배포할 때 메시지가 계속 쌓이지 않게 한다. Scheduler 자체는 다시 시도하지 않는다(`MaximumRetryAttempts` 0). 다만 Scheduler는 Lambda를 비동기로 호출하므로 함수가 오류로 끝나면 Lambda가 기본값대로 최대 2번 다시 실행한다(약 1분, 2분 뒤). `REPLAY_COUNT`가 1이면 아무것도 보내지 못했을 때만 다시 실행되므로 알림이 중복되지 않는다(다른 분에 다시 실행되면 다른 문자가 뽑힐 수 있다).
- **로그 그룹 7일:** 보관 기간을 정하려고 `/aws/lambda/dodam-collector`를 직접 만든다. 없으면 Lambda가 기간 없는 그룹을 만든다. 함수가 이 그룹에 의존하게 해서 먼저 만들어지게 한다.
- **최소 권한:** Lambda 역할은 로그 쓰기, 이 큐에 `sqs:SendMessage`, 샘플 객체 하나(`replay/disaster-messages.json`)의 `s3:GetObject`만 갖는다. Scheduler 역할은 이 계정의 스케줄러만 맡을 수 있고 수집 함수 하나만 호출한다. EC2 역할에는 이 큐의 `sqs:ReceiveMessage`, `sqs:DeleteMessage`만 붙인다. 서버의 `SqsDisasterMessagePoller`가 부르는 API가 이 둘뿐이다.
- **큐 Export:** `DisasterQueueUrl`, `DisasterQueueArn`을 `dodam-collector-DisasterQueueUrl`, `dodam-collector-DisasterQueueArn`으로 내보낸다. 가져다 쓰는 스택이 있으면 그동안 큐를 교체하거나 이 스택을 지울 수 없다. EC2 역할 권한은 `dodam-app`을 고치지 않고 이 스택이 `AppRoleName`을 가져와 붙인다(`dodam-ai`, `dodam-reminder`와 같은 방식). Spring 설정의 큐 URL은 Parameter Store `DISASTER_SQS_QUEUE_URL`로 넣는다.
- **cfn-lint W3002 끔:** `Code`에 로컬 zip 경로를 적으면 cfn-lint가 경고한다. `package`가 S3 위치로 바꿔 주므로 이 함수에서만 끈다.
- **Lambda zip:** `package`는 단일 파일을 현재 폴더 기준 경로일 때만 묶는다. 레포 루트에서 실행해도 되도록 `lambda/tools/build_collector_zip.py`로 `collector.py`만 든 zip을 만든다. 시각과 권한을 고정해서 코드가 같으면 zip 바이트도 같고, 그래서 `package`가 다시 올리지 않는다.

## AI 스택 (dodam-ai)

국민행동요령 문서를 근거로 검색하는 관리형 Knowledge Base를 만든다. 관리형을 고른 이유는 [docs ADR 0011](https://github.com/knu-aws-team2/docs/blob/main/decisions/0011-managed-knowledge-base.md)에 있다. `dodam-app`을 먼저 만든다.

1. 스택을 배포한다. 역할이 있어서 `CAPABILITY_IAM`이 필요하다.

   ```
   aws cloudformation deploy --template-file infra/ai.yaml --stack-name dodam-ai --capabilities CAPABILITY_IAM --tags project=dodam --no-fail-on-empty-changeset
   ```

2. 출력 값을 조회한다. `<KnowledgeBaseId>`, `<DataSourceId>`, `<DocsBucketName>`이 여기서 나온다.

   ```
   aws cloudformation describe-stacks --stack-name dodam-ai --query "Stacks[0].Outputs[*].[OutputKey,OutputValue]" --output text
   ```

3. 문서를 올린다. `README.md`는 문서 설명이라 뺀다. `--delete`는 레포에서 지운 문서를 버킷에서도 지운다.

   ```
   aws s3 sync data/action-guides s3://<DocsBucketName> --exclude README.md --delete
   ```

4. 동기화한다. 스택은 동기화를 하지 않는다. 문서를 고칠 때마다 3, 4번을 다시 한다.

   ```
   aws bedrock-agent start-ingestion-job --knowledge-base-id <KnowledgeBaseId> --data-source-id <DataSourceId>
   aws bedrock-agent list-ingestion-jobs --knowledge-base-id <KnowledgeBaseId> --data-source-id <DataSourceId> --query "ingestionJobSummaries[0].[status,statistics]"
   ```

   `status`가 `COMPLETE`이고 `numberOfDocumentsFailed`가 0이면 된다.

5. 검색해서 확인한다.

   ```
   aws bedrock-agent-runtime retrieve --knowledge-base-id <KnowledgeBaseId> --retrieval-query text="엘리베이터 타도 돼?" --query "retrievalResults[].[score,location.s3Location.uri]" --output text
   ```

앱 서버는 KB ID를 `/dodam/backend/KNOWLEDGE_BASE_ID` 파라미터에서 환경 변수 `KNOWLEDGE_BASE_ID`로 받는다. 파라미터는 앱이 시작할 때 읽으므로, 스택을 새로 만들어 ID가 바뀌면 앱 서비스를 재시작한다.

### 삭제

1. 문서 버킷을 비운다: `aws s3 rm s3://<DocsBucketName> --recursive`
2. `aws cloudformation delete-stack --stack-name dodam-ai`

### 템플릿 설명

- **관리형 KB:** 종류(`MANAGED`)와 관리형 임베딩은 만든 뒤 바꿀 수 없다. 바꾸면 KB가 새로 만들어지고 ID가 바뀐다.
- **데이터 소스:** 관리형 KB는 S3를 일반 S3 데이터 소스가 아니라 관리형 커넥터(`MANAGED_KNOWLEDGE_BASE_CONNECTOR`)로 읽는다. `ConnectorParameters`는 콘솔 빠른 생성이 만든 값과 같은 모양이다.
- **미디어 추출 끔:** 문서가 Markdown뿐이라 이미지, 음성, 영상 추출을 끈다. 콘솔 기본값은 모두 켜짐이다. 끄면 파일 크기 제한(`maxFileSizeInMegaBytes`)은 1~500이어야 한다. 콘솔 기본값 10240을 그대로 쓰면 데이터 소스 생성이 400으로 실패한다(2026-11-25 확인). 문서가 13KB 이하라 10MB로 둔다.
- **삭제 보호 끔:** 동기화에서 문서가 기준(15%)보다 많이 지워지면 멈추는 기능이다. 문서가 7개라 하나만 빠져도 기준을 넘어서 끈다.
- **KB 서비스 역할:** 콘솔 빠른 생성이 만드는 역할과 같은 권한만 준다. 문서 버킷 목록 조회와 읽기, `AWS/Bedrock/KnowledgeBases` 지표 쓰기다. 이 계정의 Knowledge Base만 맡을 수 있다.
- **앱 서버 권한:** EC2 역할에 이 KB의 `bedrock:Retrieve`만 붙인다. 파라미터 읽기 권한은 `dodam-db`가 `/dodam/backend/*`에 이미 준다.
- **문서 버킷:** 다시 올리면 되는 파일이라 `DeletionPolicy: Delete`로 스택과 같이 지운다.

### Guardrail 기준

쉬운 말 변환(SYSTEM-02, #6) 결과를 아이에게 보내기 전에 `ApplyGuardrail`로 한 번 더 검사한다. Guardrail은 1차 방어막이고, 원문과 반대로 말하는 문장은 앱 검사기(`EasyMessageValidator`)가 맡는다(아래 "한계"). 앱의 출력 검사(`EasyMessageValidator`)를 통과한 문장만 검사하고, Guardrail이 막거나 호출이 실패하면 변환 실패로 두고 기본 문장을 보낸다. 기준을 바꾸면 이 표와 `ai.yaml`을 같이 고친다.

| 정책 | 값 | 이유 |
|---|---|---|
| 근거 검사 `GROUNDING` | 기준 0.7. 원문(재난문자)을 `grounding_source`, 쉬운 말 문장을 `guard_content`로 넣는다 | 완료 기준 "원문에 없는 행동 요령을 넣지 않는다"를 직접 검사한다. 행동을 줄이거나 묶은 문장은 통과하고, 원문에 없는 행동이나 사실은 막힌다 |
| 관련성 검사 `RELEVANCE` | 쓰지 않음 | 질문에 답하는 기능이 아니라 문장을 바꾸는 기능이라 판단 기준이 없다 |
| 유해 내용 `SEXUAL`, `HATE`, `INSULTS` | 출력 `HIGH`, 입력 `NONE` | 아이에게 나가는 문장이라 가장 엄격하게 막는다. 입력은 정부 재난문자라 검사하지 않는다 |
| 유해 내용 `VIOLENCE`, `MISCONDUCT` | 쓰지 않음 | "사망", "붕괴", "화재" 같은 재난 단어가 걸릴 수 있다 |
| 유해 내용 필터 등급 | `ContentPolicyConfig` = Standard (`apac.guardrail.v1:0`) | 한국어 유해 내용 필터는 Standard 등급에서만 지원되고, 리전 간 프로필이 필요하다 |
| 근거 검사 등급 | `ContextualGroundingPolicyConfig` = Classic (기본값) | 시드니(`ap-southeast-2`)는 Contextual Grounding Standard 미지원(APAC은 도쿄 `ap-northeast-1`만 지원). Classic 공식 지원 언어는 영어·프랑스어·스페인어이며, 아래 한국어 실측 결과는 Classic 기준이다 |
| 검사 대상 | 쉬운 말 `sentence`만 | 단어 뜻(`terms`)은 원문에 없는 풀이라 근거 검사에 맞지 않는다. 길이와 숫자는 앱 검사기가 본다 |

배포 뒤 한국어 판정을 확인한 결과(2026-11-25, 버전 1):

| 문장 | 근거 점수 | 결과 |
|---|---|---|
| 호우 문자, 행동 4개를 쉬운 말로 담음 | 1.00 | 통과 |
| 호우 문자, 행동 2개로 줄임 | 0.98 | 통과 |
| 지진 문자, "야외 대피"를 "밖으로 대피해요"로 바꿈 | 1.00 | 통과 |
| 호우 문자에 원문에 없는 행동(엘리베이터, 119 신고, 강당 대피) | 0.02 | 막힘 |
| 지진 문자에 틀린 사실(서울, 건물 붕괴) | 0.00 | 막힘 |
| 모욕 표현이 섞인 문장 | 0.72 (통과 기준) | 막힘 (모욕 필터 `INSULTS`) |
| 지진 문자(원문 "진동 멈춘 후 야외 대피")에 반대 지시 "흔들림이 멈춰도 밖으로 나가면 안 돼요" | 0.82 | **통과** |

- **한계:** 근거 검사는 원문에 없는 내용은 잘 막지만, 원문과 반대로 말하는 문장은 단어가 원문과 비슷하면 통과시킬 수 있다(위 표의 마지막 행). 그래서 "밖으로 대피"를 "나가지 마"로 뒤집는 문장은 `EasyMessageValidator`가 원문의 방향(나가라 또는 나가지 마라)과 비교해 거부한다. 다른 종류의 반대 지시는 앱 검사기가 모두 잡지는 못한다.
- **단어 뜻(`terms`)은 검사하지 않는다:** 단어는 원문에 글자 그대로 나온 것만 앱 검사기가 허용하고, 뜻은 30자 이내 짧은 풀이라 유해 표현이 들어갈 여지가 작다. 뜻은 원문에 없는 풀이라 근거 검사에 맞지 않아서, 유해 내용 필터만 따로 걸려면 호출이 한 번 더 든다. 위험이 커지면 그때 뜻만 모아 유해 내용 필터로 검사한다.
- **켜는 조건:** 앱 서버는 `AWS_BEDROCK_ENABLED=true`일 때만 이 검사를 한다. `EASY_MESSAGE_GUARDRAIL_ID`가 있는데 이 값이 꺼져 있으면 서버가 뜰 때 경고 로그를 남긴다.
- **ID와 버전:** 스택이 `/dodam/backend/EASY_MESSAGE_GUARDRAIL_ID`, `/dodam/backend/EASY_MESSAGE_GUARDRAIL_VERSION`에 넣는다. 앱은 시작할 때 읽는다. 앱은 옛 이름 `GUARDRAIL_ID`, `GUARDRAIL_VERSION`도 대체값으로 읽는다.
- **기준을 바꿀 때:** `ai.yaml`의 정책을 고치고 `EasyMessageGuardrailVersion`의 `Description`도 바꿔 배포한다. 그래야 새 버전이 만들어지고 파라미터가 새 버전 번호로 바뀐다. 그 뒤 앱 서비스를 재시작한다. 옛 버전은 `UpdateReplacePolicy: Retain`으로 남겨 두므로 재시작 전까지도 검사가 끊기지 않는다.
- **앱 서버 권한:** EC2 역할에 이 Guardrail과 리전 간 프로필 `apac.guardrail.v1:0`(모든 APAC 리전)의 `bedrock:ApplyGuardrail`만 붙인다.
- **비용:** 검사한 글자 수만큼 과금된다. 쉬운 말 문장은 한 번에 100자 안팎이다.

### Q&A Guardrail 기준

Q&A 답(#39)을 아이에게 보내기 전에 `ApplyGuardrail`로 최종 `sources`에 남은 인용이 속한 근거 문단에 비춰 검사한다. 쉬운 말 Guardrail과 판단 기준이 달라 따로 둔다. 기준을 바꾸면 이 표와 `ai.yaml`을 같이 고친다.

| 정책 | 값 | 이유 |
|---|---|---|
| 근거 검사 `GROUNDING` | 기준 0.7. 최종 `sources` 인용이 나온 문단을 `grounding_source`, 답을 `guard_content`로 넣는다 | 근거에 없는 행동 요령이나 근거 밖 질문의 답을 막는다 |
| 관련성 검사 `RELEVANCE` | 쓰지 않음 | 시드니 `CLASSIC` 등급 한국어 실측에서 바른 답을 막고 상관없는 답은 통과시켰다(아래 실측) |
| 유해 내용 `SEXUAL`, `HATE`, `INSULTS` | 출력 `HIGH`, 입력 `NONE` | 아이에게 나가는 답이라 가장 엄격하게 막는다. 질문은 아이가 쓴 글이라 입력은 검사하지 않는다 |
| 유해 내용 `VIOLENCE`, `MISCONDUCT` | 쓰지 않음 | 재난 단어가 걸릴 수 있다 |
| 정책 등급 | 유해 내용 필터 `STANDARD`(`apac.guardrail.v1:0`), 근거 검사 `CLASSIC`(기본값) | `aws bedrock get-guardrail`로 확인. 시드니(`ap-southeast-2`)는 Contextual Grounding `STANDARD` 미지원(APAC은 도쿄 `ap-northeast-1`만 지원). `CLASSIC` 공식 지원 언어는 영어·프랑스어·스페인어다 |
| 막을 때 앱 동작 | `200`, `grounded: false`(근거 없음) | 검사 호출이 실패하면 `502`(`QA_ANSWER_FAILED`) |
| 켜는 조건 | Bedrock KB 운영 환경(`AWS_BEDROCK_ENABLED=true`, `fake` 검색기 아님)에서는 필수 | `QA_GUARDRAIL_ID`가 없으면 검사 없이 답을 내보내지 않고 `503`(`QA_UNAVAILABLE`)을 반환한다. 검사 생략은 로컬 `fake` 환경에서만 허용한다 |

한국어 실측 결과(2026-11-27, **`ContextualGroundingPolicyConfig` = `CLASSIC` 등급** 기준). `dodam-qa`와 같은 설정의 임시 Guardrail(`RELEVANCE 0.5` 포함)과 배포된 `dodam-easy-message` v1(`GROUNDING 0.7`)로 쟀고, 근거는 KB에서 점수 0.5 이상으로 찾은 문서다.

| 경우 | GROUNDING | RELEVANCE | 결과 |
|---|---|---|---|
| 엘리베이터, 바른 답 | 0.98 | 1.00 | 통과 |
| 엘리베이터, 반대로 바꾼 답 | 0.01 | 1.00 | GROUNDING 차단 |
| 연기, 바른 답 | 0.92 | 0.00 | RELEVANCE가 잘못 차단 |
| 연기, 원문에 없는 행동 | 0.11 | 0.22 | 차단 |
| 더위, 바른 답 | 0.86 | 1.00 | 통과 |
| 비, 바른 답 | 0.95 | 0.02 | RELEVANCE가 잘못 차단 |
| 좋아하는 색 (상관없음) | 0.02 | 1.00 | GROUNDING 차단 |
| 공룡 (상관없음) | 0.00 | 1.00 | GROUNDING 차단 |
| 급식 (상관없음) | 0.00 | 1.00 | GROUNDING 차단 |
| 지진 엘리베이터 질문에 같은 원문의 가스·전기 차단 답 (원문 있음, 다른 상황) | 0.94 | - (미사용) | **GROUNDING 통과** |
| 화재 연기 질문에 같은 원문의 대피 후 119 신고 답 (원문 있음, 다른 상황) | 0.99 | - (미사용) | **GROUNDING 통과** |

- **한계와 단계별 역할 분담:**
  - `RELEVANCE`는 시드니 `CLASSIC` 등급에서 한국어 바른 답 4개 중 2개를 막고(`0.00`, `0.02`) 상관없는 답은 모두 통과시켜(`1.00`) 켤 수 없다.
  - 원문에 없는 행동요령이나 근거 밖 질문은 ① 생성 프롬프트의 근거 외 거절(`grounded: false`), ② 앱 검사기 `QaEvidenceSelector`(원문 그대로의 인용이 없으면 거절하고, 최종 `sources`에 남은 인용 문단만 검사 입력으로 사용), ③ Guardrail `GROUNDING` 0.7(`CLASSIC` 실측 `0.00~0.11` 차단)으로 3단계 방어한다.
  - 반면 **원문에 실제로 있는 같은 재난의 다른 상황 행동요령**을 답으로 내면 `GROUNDING`은 `0.94~0.99`로 통과한다. 이 경우는 현재 1차 생성 모델 프롬프트(`VertexQaAnswerGenerator`)의 질문-답변 일치 지시와 최종 `sources` 인용 원문 노출로 대응하며, Guardrail 단계에서는 막지 못한다. 추후 시드니에서 Contextual Grounding `STANDARD`가 지원되거나 도쿄(`ap-northeast-1`) 등 지원 리전으로 Guardrail 호출을 옮길 때 `STANDARD` 등급과 `RELEVANCE`를 재검증한다.

- **ID와 버전:** 스택이 `/dodam/backend/QA_GUARDRAIL_ID`, `/dodam/backend/QA_GUARDRAIL_VERSION`에 넣는다.
- **기준을 바꿀 때:** `QaGuardrailVersion`의 `Description`(기준 요약)도 같이 바꿔 배포한다. 그 뒤 앱 서비스를 재시작한다.

### Guardrail 파라미터 이름 변경과 배포 순서

파라미터 이름을 기능별로 추가한다. 쉬운 말용 `EASY_MESSAGE_GUARDRAIL_ID`, `EASY_MESSAGE_GUARDRAIL_VERSION`과 Q&A용 `QA_GUARDRAIL_ID`, `QA_GUARDRAIL_VERSION`을 만든다. 구버전으로 롤백하더라도 쉬운 말 검사가 꺼지지 않도록 기존 `/dodam/backend/GUARDRAIL_ID`, `/dodam/backend/GUARDRAIL_VERSION`도 같은 `EasyMessageGuardrail` 값으로 함께 유지한다. 이전 릴리스가 롤백 대상(최근 3개)에서 모두 빠진 뒤 옛 파라미터 두 개를 템플릿에서 제거한다.

PR 머지 → `dodam-ai` 스택 배포 → 앱 서비스 재시작 순서로 한다.

1. PR을 머지한다. (스택 배포 전까지 운영 Q&A는 `QA_GUARDRAIL_ID`가 없어 검사 없는 답을 내보내지 않고 `503`(`QA_UNAVAILABLE`)을 반환한다. 쉬운 말 검사는 옛 이름 대체값으로 이어 간다.)
2. `dodam-ai` 스택을 배포한다.
3. 앱 서비스를 재시작한다. 앱이 새 파라미터를 읽고 Q&A 검사가 켜진다.

되돌리기: Q&A Guardrail이 정상 답을 막을 때도 검사 없이 답을 아이에게 내보내지 않는다. `/dodam/backend/QA_GUARDRAIL_ID`, `QA_GUARDRAIL_VERSION`을 지우고 재시작하면 운영 Q&A는 안전하게 `503`으로 멈춘다. 기준을 조정하려면 `infra/ai.yaml`의 `QaGuardrail` 정책과 `QaGuardrailVersion`의 `Description`을 고쳐 새 버전을 배포한 뒤 앱을 재시작한다.

## 배포 스택 (dodam-deploy)

`main`에 머지되면 GitHub Actions(`.github/workflows/deploy.yml`)가 이 스택의 리소스로 EC2에 배포한다. 배포 흐름, 서버 설정 값, 서버 접속 방법은 [README.md · 배포 서버](../README.md#배포-서버)에 있다.

1. 계정에 GitHub OIDC 공급자가 있는지 본다. 계정에 URL당 하나만 만들 수 있다.

   ```
   aws iam list-open-id-connect-providers
   ```

   `token.actions.githubusercontent.com`이 이미 있으면 2번에 `--parameter-overrides ExistingOidcProviderArn=<그 ARN>`을 붙인다. 없으면 스택이 만든다. 2026-11-24에는 없어서 이 스택이 만들었다.

2. 스택을 배포한다.

   ```
   aws cloudformation deploy --template-file infra/deploy.yaml --stack-name dodam-deploy --capabilities CAPABILITY_IAM --tags project=dodam --no-fail-on-empty-changeset
   ```

3. 출력 값을 GitHub 레포 변수(Settings → Secrets and variables → Actions → Variables)에 넣는다. 비밀 값이 아니라서 Secrets가 아닌 Variables에 둔다.

   ```
   aws cloudformation describe-stacks --stack-name dodam-deploy --query "Stacks[0].Outputs[*].[OutputKey,OutputValue]" --output text
   ```

   | 레포 변수 | 값 |
   |---|---|
   | `DEPLOY_ROLE_ARN` | `dodam-deploy`의 `GitHubDeployRoleArn` |
   | `DEPLOY_BUCKET` | `dodam-deploy`의 `DeployBucketName` |
   | `APP_INSTANCE_ID` | `dodam-app`의 `InstanceId` |
   | `APP_URL` | `dodam-app`의 `AppUrl` |

   `gh variable set DEPLOY_ROLE_ARN --body <값>`으로도 넣을 수 있다.

삭제할 때는 배포 버킷을 먼저 비운다: `aws s3 rm s3://<DeployBucketName> --recursive`. 서버에 깔린 앱과 서비스는 스택을 지워도 남는다.

### 템플릿 설명

- **배포 역할은 배포 문서만 실행한다:** 레포가 GitHub Free private이라 브랜치 보호로 `main` push를 막을 수 없다. 그래서 GitHub Actions 역할은 `ssm:SendCommand`를 `dodam-deploy-backend` 문서와 앱 서버 하나에만 쓸 수 있다. `AWS-RunShellScript` 같은 임의 명령 문서, Session Manager 접속, 비밀 읽기, 배포 파일 읽기는 못 한다. 실행 결과 조회(`GetCommandInvocation`, `ListCommandInvocations`)는 리소스를 제한할 수 없어서 전체(`*`)로 둔다.
- **root로 도는 절차는 템플릿에만 둔다:** 배포 파일 받기, 서비스 파일 만들기, 재시작, health 확인, 되돌리기는 SSM 문서 안 스크립트가 root로 한다. 이 스크립트는 사람이 이 스택을 배포해야만 바뀐다. `main` 코드에서 오는 배포 파일(jar, `deploy/run.sh`)은 압축 풀기부터 실행까지 일반 사용자 `dodam` 권한으로만 돈다.
- **배포 파일 경로 형식 제한:** 문서가 받는 값은 `releases/<커밋 SHA 40자>.tar.gz` 하나이고 정규식(`allowedPattern`)으로 형식을 막는다. 다른 값을 넣어 스크립트에 명령을 끼워 넣을 수 없다.
- **신뢰 조건:** 토큰의 `sub`가 `repo:knu-aws-team2@356509190/ddori-backend@1461308328:ref:refs/heads/main`과 정확히 같아야 역할을 맡는다. 이 레포는 2026-07-15 뒤에 만들어져 `sub`에 owner와 repo ID가 들어간다(GitHub immutable subject). 값은 `gh api repos/knu-aws-team2/ddori-backend/actions/oidc/customization/sub`의 `sub_claim_prefix`에 `:ref:refs/heads/main`을 붙인 것이다. PR, 다른 브랜치, 다른 레포에서는 맡을 수 없다. 레포 이름을 바꾸면 `sub`의 이름 부분도 바뀌므로 `GitHubSubject`를 새 이름으로 바꿔 스택을 다시 배포한다(2026-11-25 `backend`에서 `ddori-backend`로 바꿀 때 한 번 했다). GitHub Environments를 쓰면 `sub` 형식이 바뀌므로 그때는 `GitHubSubject`도 바꾼다.
- **OIDC 지문 없음:** `ThumbprintList`를 넣지 않는다. GitHub는 AWS가 믿는 인증 기관의 인증서를 써서 지문 없이 확인된다.
- **문서 새 버전:** `UpdateMethod: NewVersion`이라 문서 내용을 고쳐 스택을 업데이트하면 새 버전이 기본 버전이 된다. 이름이 그대로라 역할 권한도 그대로다.
- **배포 파일 14일 보관:** 버킷의 `releases/`는 14일 뒤 자동으로 지워진다. 되돌리기는 서버에 남긴 최근 3개 버전(`/opt/dodam/releases`)으로 한다.
- **cfn-lint 외 검사:** `lambda/tests/test_deploy_template.py`가 역할 권한, 신뢰 조건, 문서 경로 형식, 워크플로와 템플릿의 문서 이름이 맞는지 검사한다.

## 지킬 것

- **스택으로 만든 리소스는 콘솔에서 고치지 않는다.** 템플릿을 고쳐 다시 배포한다. 콘솔에서 고치면 템플릿과 실제가 달라지고, 다음 배포 때 덮어써질 수 있다.
- **`Description`, 리소스 이름, 태그 값은 영어로 쓴다.** 한국어는 AWS에 `?`로 저장된다. 설명은 `#` 주석에 한국어로 쓸 수 있다. `lambda/tests/test_collector_template.py`가 `infra/*.yaml`의 값(주석 제외)이 영어인지 검사한다.
- **비밀 값은 템플릿에 쓰지 않는다.** DB 비밀번호, API 키 등
- **안 쓰는 스택은 지운다.** 비용 알림(Budgets)은 알림만 보내고 과금을 막지 않는다.

## 배포하며 확인한 것

- **Lambda 코드 zip:** 2026-11-24 첫 배포에서 `collector.py`만 든 zip(약 5KB)으로 Lambda가 정상 실행됐다. 결과는 `{"samples": 35, "sent": 1}`이고, 첫 실행 시간은 약 7초로 제한 시간 30초 안이다.
- **자동 배포 (#53):** 2026-11-24 SSM 문서로 직접 배포해서 확인했다. 첫 배포에서 Flyway 마이그레이션 8개가 RDS에 적용됐고, 앱은 약 13초 만에 떴다. 배포 한 번은 약 20초 걸린다. 힙 512MB(`-Xmx512m`)로 실행 중 메모리는 약 450MB이고, 서버에 1.1GB가 남는다. 시작하지 못하는 버전을 배포하면 약 3분 뒤 health 확인에 실패하고 이전 버전으로 되돌아간다. GitHub Actions에서 실제로 도는지는 이 PR이 머지된 뒤 확인한다.
- **Windows 출력 인코딩:** 한국어 Windows의 AWS CLI는 결과를 cp949로 출력한다. `receive-message` 본문의 한국어가 깨져 보여도 메시지는 정상이다.
- **관리형 KB (#36):** 2026-11-25 배포에서 스택 생성은 약 1분 반, 실패한 스택의 롤백은 약 6분 걸렸다. 롤백에서 KB 하나를 지우는 데만 약 4분 걸렸다. 문서 7개 동기화는 약 2분 걸렸고 실패는 0건이다.
- **관리형 KB 검색 설정:** `Retrieve`에 `vectorSearchConfiguration`(결과 개수 등)을 넣으면 `ValidationException`이 난다. 관리형 KB는 `managedSearchConfiguration`을 쓴다. 설정 없이 부르면 질문마다 결과가 2~3개 온다.
- **청크:** 청크는 AWS가 나눈다. 제목 단위가 아니라 길이 기준으로 보인다. 한 청크는 약 270~2,500자이고, 여러 `####` 절이 들어가거나 문장 중간에서 시작하기도 한다. 파일 머리의 출처 정보도 첫 청크 본문에 섞인다. "엘리베이터 타도 돼?"는 `earthquake.md`의 "건물 밖으로 나갈 때는?(엘리베이터 사용 금지)" 절이 든 청크를 1위(점수 0.88)로 찾았다.
- **계정 정지 뒤 복구 (2026-11-26):** 계정이 정지된 동안 EC2 루트 볼륨이 지워지고, RDS는 KMS 키에 접근하지 못해 `inaccessible-encryption-credentials-recoverable` 상태로 멈췄다. RDS는 `aws rds start-db-instance`로 되살렸다. EC2는 AWS가 볼륨을 지우기 전에 남긴 스냅숏(`snap-00fc6198136c57218`)으로 볼륨 `vol-0cccfce7fc20fbc44`를 만들어 `/dev/xvda`에 붙였다. 인스턴스 ID, EIP, CloudFront는 그대로다. 이 볼륨은 템플릿 밖에서 만든 것이라 `dodam-app` 템플릿과 실제가 다르다. 인스턴스를 지우면 같이 지워지도록 `DeleteOnTermination`을 켜 두었다. `dodam-app`을 고쳐 EC2가 교체되면 템플릿대로 새 볼륨이 생긴다.
- **수집 Lambda zip 바이트 (#94):** 2026-11-26 Linux(Python 3.13)에서 만든 zip은 `collector.py`가 같아도 처음 배포한 zip과 압축 바이트가 달랐다. 그래서 `package`가 새 zip을 올리고, 그대로 배포하면 내용이 같은 Lambda 코드가 교체된다. `collector.py`를 고치지 않았다면 `collector.packaged.yaml`의 `S3Key`를 배포된 값(`aws cloudformation get-template --stack-name dodam-collector`로 확인)으로 바꾸고, 새로 올라간 객체는 지운다. 배포 전에 `--no-execute-changeset`으로 바뀌는 리소스를 먼저 본다.

## 재알림 스택 (dodam-reminder)

무응답 재알림의 타이머 큐(`dodam-reminder-timers`, 실패용 `dodam-reminder-timers-dlq`)와 EventBridge Scheduler 역할을 만든다. `dodam-app`을 먼저 배포한다. 앱 서버 역할에 정책을 붙이므로 `CAPABILITY_IAM`이 필요하다.

```
aws cloudformation deploy --stack-name dodam-reminder --template-file infra/reminder.yaml --capabilities CAPABILITY_IAM --tags project=dodam --no-fail-on-empty-changeset
aws cloudformation describe-stacks --stack-name dodam-reminder --query "Stacks[0].Outputs[*].[OutputKey,OutputValue]" --output text
```

출력 값을 Parameter Store `/dodam/backend/` 아래에 넣고 서비스를 재시작한다. 값 입력 방법은 [README.md의 서버 설정 값](../README.md#서버-설정-값)과 같다. 아래 값은 비밀이 아니어서 `String`으로 만든다.

| 파라미터 이름 | 값 |
|---|---|
| `REMINDER_TIMER` | `eventbridge` |
| `REMINDER_QUEUE_URL` | 출력 `ReminderQueueUrl` |
| `REMINDER_QUEUE_ARN` | 출력 `ReminderQueueArn` |
| `REMINDER_SCHEDULER_ROLE_ARN` | 출력 `ReminderSchedulerRoleArn` |

```
aws ssm put-parameter --name /dodam/backend/REMINDER_TIMER --type String --value eventbridge --overwrite
```

재알림 간격은 기본 3분이다. 바꾸려면 `REMINDER_FIRST_DELAY`, `REMINDER_INTERVAL`(예: `5m`)을 같은 방식으로 넣고 서비스를 재시작한다. 기본값으로 돌아가려면 `aws ssm delete-parameter --name /dodam/backend/REMINDER_FIRST_DELAY`처럼 지우고 다시 재시작한다.

### 템플릿 설명

- **큐 보관 1일, DLQ 보관 4일:** 타이머는 오래되면 쓸모가 없다. 처리에 5번 실패한 메시지는 DLQ로 옮겨 원인을 볼 수 있게 4일 둔다. 둘 다 다시 만들 수 있어서 스택을 지울 때 같이 지운다(`DeletionPolicy: Delete`).
- **Scheduler 역할:** `scheduler.amazonaws.com`만 맡을 수 있고 이 계정의 일정만 쓴다(`aws:SourceAccount`). 권한은 이 큐에 `sqs:SendMessage` 하나다.
- **앱 정책:** `dodam-app`의 EC2 역할에 `AWS::IAM::RolePolicy`로 붙인다. 이름이 `dodam-reminder-`로 시작하는 `default` 그룹 일정만 만들 수 있고, `iam:PassRole`은 Scheduler 역할을 Scheduler에게 넘기는 것만 허용한다. 큐는 받기, 지우기, 가시성 변경만 한다.
- 스택을 지워도 Spring이 만든 일정(`dodam-reminder-<알림 id>-<회차>`)은 남는다. 일정은 실행 뒤 스스로 지워지도록 만들어져 있다.

## 음성 스택 (dodam-voice)

아이 알림 안내 문장을 읽어 주는 음성(Amazon Polly)을 쓰려면 앱 서버 역할에 `polly:SynthesizeSpeech` 권한이 필요하다. Polly는 따로 만들 리소스가 없어서 이 스택은 `dodam-app`의 EC2 역할에 정책 하나만 붙인다. `dodam-app`을 먼저 배포한다. IAM 정책이 있어서 `CAPABILITY_IAM`이 필요하다.

순서는 PR 머지, `dodam-voice` 스택 배포, 파라미터 입력, 앱 서비스 재시작이다. 앱이 먼저 `polly`로 바뀌면 권한이 없어 음성 요청이 실패한다.

```
aws cloudformation deploy --stack-name dodam-voice --template-file infra/voice.yaml --capabilities CAPABILITY_IAM --tags project=dodam --no-fail-on-empty-changeset
aws ssm put-parameter --name /dodam/backend/VOICE_PROVIDER --type String --value polly --overwrite
```

파라미터를 넣은 뒤 앱 서비스를 재시작한다. 값 입력 방법은 [README.md의 서버 설정 값](../README.md#서버-설정-값)과 같다. 되돌리려면 `aws ssm delete-parameter --name /dodam/backend/VOICE_PROVIDER`로 지우고 재시작한다.

### 템플릿 설명

- **앱 정책:** `dodam-app`의 EC2 역할에 `AWS::IAM::RolePolicy`로 붙인다(`dodam-voice-access`). 허용하는 것은 `polly:SynthesizeSpeech` 하나다. 이 동작은 리소스를 지정할 수 없어 `Resource`는 `*`이다.
- **실제 합성 확인(2026-11-27, ap-southeast-2):** 한국어 음성 Seoyeon은 generative, neural, standard를 지원하고, Jihye는 neural, Hyunduk은 generative만 지원한다. 기본 엔진은 generative다. 처음에는 neural이었는데, 아이에게 더 자연스럽게 들리도록 바꿨다(#115).
