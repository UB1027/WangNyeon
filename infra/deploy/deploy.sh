#!/usr/bin/env bash
# EC2에서 root로 돈다. GitHub Actions가 SSM Run Command로 부른다.
#   사용: deploy.sh <git-sha> <aws-region>
# 같은 커밋의 compose.prod.yml을 받고, 비밀값은 SSM Parameter Store에서 읽어 .env로 쓴 뒤 새 이미지로 바꾼다.
set -euo pipefail

SHA="${1:?커밋 SHA가 필요합니다}"
REGION="${2:?AWS 리전이 필요합니다}"
REPO="UB1027/WangNyeon"
IMAGE="ghcr.io/ub1027/wangnyeon:${SHA}"
DIR=/opt/wangnyeon

mkdir -p "$DIR"
cd "$DIR"

curl -fsSL "https://raw.githubusercontent.com/${REPO}/${SHA}/infra/deploy/compose.prod.yml" -o compose.yml

param() {
    aws ssm get-parameter --region "$REGION" --name "/wangnyeon/$1" --with-decryption \
        --query Parameter.Value --output text
}

# 하나라도 못 읽으면 여기서 멈춘다. (heredoc 안의 $(...)는 실패해도 set -e가 잡지 못해서 먼저 변수에 담는다)
DB_PASSWORD="$(param DB_PASSWORD)"
GENRANK_KEY="$(param GENRANK_KEY)"
ORIGIN_SECRET="$(param ORIGIN_SECRET)"
if [[ "$GENRANK_KEY" == "CHANGE_ME" ]]; then
    echo "SSM /wangnyeon/GENRANK_KEY에 실제 키를 넣어 주세요 (infra/terraform/README.md 3단계)." >&2
    exit 1
fi

# .env는 root만 읽는다.
umask 077
cat > .env.new <<EOF
APP_IMAGE=${IMAGE}
DB_PASSWORD=${DB_PASSWORD}
GENRANK_KEY=${GENRANK_KEY}
ORIGIN_SECRET=${ORIGIN_SECRET}
EOF
mv .env.new .env

docker compose pull app
docker compose up -d --remove-orphans

# 앱이 DB까지 붙어 요청을 받을 준비가 됐는지 본다 (readiness에 DB가 들어 있다). 최대 2분.
for _ in $(seq 1 60); do
    if curl -fsS http://localhost/readyz >/dev/null; then
        echo "배포 완료: ${IMAGE}"
        docker image prune -f >/dev/null
        exit 0
    fi
    sleep 2
done

echo "앱이 2분 안에 준비되지 않았습니다. 마지막 로그:" >&2
docker compose logs --tail 80 app >&2
exit 1
