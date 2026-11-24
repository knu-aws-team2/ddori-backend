#!/bin/bash
# 배포 서버에서 systemd 서비스 dodam-backend가 실행한다. 일반 사용자 dodam 권한으로 돈다.
# 서비스 파일은 infra/deploy.yaml의 SSM 문서가 만든다. AWS_REGION, DB_SECRET_ARN을 거기서 넘겨준다.
#
# 설정 값을 AWS에서 읽어 환경 변수로 넣고 Spring Boot를 실행한다. 값은 파일에 쓰지 않는다.
#   Parameter Store /dodam/backend/<이름> → 환경 변수 <이름> (예: /dodam/backend/JWT_SECRET → JWT_SECRET)
#   RDS 비밀(Secrets Manager)            → DB_USERNAME, DB_PASSWORD
# 서비스가 시작될 때마다 다시 읽는다. 값을 바꾸면 서비스를 재시작한다: sudo systemctl restart dodam-backend
set -euo pipefail

: "${AWS_REGION:?AWS_REGION is not set}"
: "${DB_SECRET_ARN:?DB_SECRET_ARN is not set}"

params=$(aws ssm get-parameters-by-path --region "$AWS_REGION" --path /dodam/backend --with-decryption \
  --query 'Parameters[].[Name,Value]' --output text)
while IFS=$'\t' read -r name value; do
  key=${name##*/}
  # 환경 변수 이름 꼴(대문자, 숫자, _)인 것만 넣는다.
  if [[ $key =~ ^[A-Z][A-Z0-9_]*$ ]]; then
    export "$key=$value"
  fi
done <<< "$params"

secret=$(aws secretsmanager get-secret-value --region "$AWS_REGION" --secret-id "$DB_SECRET_ARN" \
  --query SecretString --output text)
DB_USERNAME=$(python3 -c 'import json, sys; print(json.load(sys.stdin)["username"])' <<< "$secret")
DB_PASSWORD=$(python3 -c 'import json, sys; print(json.load(sys.stdin)["password"])' <<< "$secret")
export DB_USERNAME DB_PASSWORD
unset params secret

# t4g.small 메모리 2GB 중 힙은 512MB까지 쓴다. 메모리가 모자라면 멈춰 있지 않고 종료해서 systemd가 다시 띄운다.
exec java -Xms256m -Xmx512m -XX:+ExitOnOutOfMemoryError -jar "$(dirname "$0")/app.jar"
