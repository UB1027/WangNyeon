#!/usr/bin/env bash
# EC2에서 root로 돈다. GitHub Actions가 SSM Run Command로 부른다.
#   사용: deploy.sh <git-sha> <aws-region>
# 같은 커밋의 compose.prod.yml을 받고, 비밀값은 SSM Parameter Store에서 읽어 .env로 쓴 뒤 새 이미지로 바꾼다.
# 새 버전이 2분 안에 준비되지 않으면 직전 버전으로 되돌린다.
set -euo pipefail

SHA="${1:?커밋 SHA가 필요합니다}"
REGION="${2:?AWS 리전이 필요합니다}"
REPO="UB1027/WangNyeon"
IMAGE_REPO="ghcr.io/ub1027/wangnyeon"
IMAGE="${IMAGE_REPO}:${SHA}"
DIR=/opt/wangnyeon

mkdir -p "$DIR"
cd "$DIR"

param() {
    aws ssm get-parameter --region "$REGION" --name "/wangnyeon/$1" --with-decryption \
        --query Parameter.Value --output text
}

# 하나라도 못 읽으면 여기서 멈춘다. 아직 아무것도 바꾸지 않았다.
# (heredoc 안의 $(...)는 실패해도 set -e가 잡지 못해서 먼저 변수에 담는다)
DB_PASSWORD="$(param DB_PASSWORD)"
GENRANK_KEY="$(param GENRANK_KEY)"
ORIGIN_SECRET="$(param ORIGIN_SECRET)"
BACKUP_BUCKET="$(param BACKUP_BUCKET)"
if [[ "$GENRANK_KEY" == "CHANGE_ME" ]]; then
    echo "SSM /wangnyeon/GENRANK_KEY에 실제 키를 넣어 주세요 (infra/terraform/README.md 3단계)." >&2
    exit 1
fi

# ---- DB 백업 ----
# user-data는 EC2를 만들 때 한 번만 돌아서(ec2.tf ignore_changes) 거기 두면 저장소에서 고쳐도 서버에 반영되지 않는다.
# 배포마다 같은 내용으로 다시 써서 저장소와 서버를 맞춘다.
cat > /usr/local/bin/wangnyeon-backup <<EOF
#!/bin/bash
# infra/deploy/deploy.sh가 배포마다 다시 쓴다. 여기를 직접 고치지 않는다.
set -euo pipefail
tmp="\$(mktemp /tmp/wangnyeon-backup.XXXXXX)"
trap 'rm -f "\$tmp"' EXIT
docker exec wangnyeon-db-1 pg_dump -U wangnyeon -d wangnyeon -Fc > "\$tmp"
# 덤프가 끝까지 온전한지 확인한 뒤에만 올린다. 바로 스트리밍으로 올리면 pg_dump가 중간에 죽어도 잘린 파일이 정상 이름으로 남는다.
docker exec -i wangnyeon-db-1 pg_restore --list < "\$tmp" > /dev/null
# 서버 시계는 UTC라 04:00 KST에 돌면 date가 전날이 된다. 파일 이름은 한국 날짜로 붙인다.
aws s3 cp "\$tmp" "s3://${BACKUP_BUCKET}/backups/\$(TZ=Asia/Seoul date +%F).dump" --region ${REGION} --only-show-errors
EOF
chmod 755 /usr/local/bin/wangnyeon-backup

cat > /etc/systemd/system/wangnyeon-backup.service <<'EOF'
[Unit]
Description=Back up wangnyeon PostgreSQL to S3
After=docker.service

[Service]
Type=oneshot
ExecStart=/usr/local/bin/wangnyeon-backup
EOF

cat > /etc/systemd/system/wangnyeon-backup.timer <<'EOF'
[Unit]
Description=Daily wangnyeon DB backup

[Timer]
OnCalendar=*-*-* 04:00:00 Asia/Seoul
Persistent=true

[Install]
WantedBy=timers.target
EOF

systemctl daemon-reload
systemctl enable --now wangnyeon-backup.timer

# ---- 새 버전으로 바꾸기 (직전 버전은 .prev로 남긴다) ----
curl -fsSL "https://raw.githubusercontent.com/${REPO}/${SHA}/infra/deploy/compose.prod.yml" -o compose.yml.new

umask 077
cat > .env.new <<EOF
APP_IMAGE=${IMAGE}
DB_PASSWORD=${DB_PASSWORD}
GENRANK_KEY=${GENRANK_KEY}
ORIGIN_SECRET=${ORIGIN_SECRET}
EOF

if [[ -f compose.yml ]]; then cp compose.yml compose.yml.prev; fi
if [[ -f .env ]]; then cp .env .env.prev; fi
mv compose.yml.new compose.yml
mv .env.new .env

docker compose pull app
docker compose up -d --remove-orphans

# 앱이 DB까지 붙어 요청을 받을 준비가 됐는지 본다 (readiness에 DB가 들어 있다). 최대 2분.
wait_ready() {
    for _ in $(seq 1 60); do
        if curl -fsS http://localhost/readyz >/dev/null; then
            return 0
        fi
        sleep 2
    done
    return 1
}

if wait_ready; then
    echo "배포 완료: ${IMAGE}"
    # 롤백용으로 최근 이미지 3개만 남긴다. 목록은 최신순이고, 지금 띄운 이미지는 지우지 않는다.
    docker images "$IMAGE_REPO" --format '{{.Repository}}:{{.Tag}}' | grep -vxF "$IMAGE" | tail -n +3 \
        | xargs -r docker rmi >/dev/null 2>&1 || true
    docker image prune -f >/dev/null
    exit 0
fi

echo "새 버전이 2분 안에 준비되지 않았습니다. 마지막 로그:" >&2
docker compose logs --tail 80 app >&2 || true

if [[ -f .env.prev && -f compose.yml.prev ]]; then
    echo "직전 버전으로 되돌립니다." >&2
    mv compose.yml.prev compose.yml
    mv .env.prev .env
    docker compose up -d --remove-orphans
    if wait_ready; then
        echo "직전 버전으로 되돌렸습니다. 배포는 실패로 끝냅니다." >&2
    else
        echo "직전 버전도 준비되지 않습니다. 서버에서 직접 확인해야 합니다." >&2
    fi
fi
exit 1