# 왕년 배포 (Terraform)

```
사용자 ──HTTPS──▶ CloudFront (*.cloudfront.net)
                    │  HTML·API: 캐시 안 함 / css·js·fonts·data: 캐시
                    ▼  HTTP + X-Origin-Verify 헤더
                  EC2 t4g.small (기본 VPC, 보안 그룹은 CloudFront IP만 80 허용)
                    ├─ app (GHCR 이미지, :80 → :8080)
                    └─ db  (postgres:17, Docker 볼륨)
                          └─ 매일 04:00 pg_dump ──▶ S3 backups/ (14일 보관)

GitHub Actions ──OIDC──▶ IAM 역할 ──SSM Run Command──▶ EC2 (22번 포트 없음)
비밀값: SSM Parameter Store /wangnyeon/*   상태: S3 wangnyeon/terraform.tfstate
```

명령은 PowerShell 기준이다. AWS CLI 로그인과 Terraform 1.10 이상이 필요하다.

## 1. 상태 버킷 만들기 (처음 한 번)

Terraform 상태를 담을 버킷이라 Terraform보다 먼저 만든다. 설정(비공개, 버전 관리, 수명 주기)은 Terraform이 맡는다.

```powershell
$account = aws sts get-caller-identity --query Account --output text
$bucket = "wangnyeon-$account"
aws s3api create-bucket --bucket $bucket --region ap-northeast-2 --create-bucket-configuration LocationConstraint=ap-northeast-2
```

## 2. 인프라 만들기

```powershell
cd infra\terraform
Copy-Item terraform.tfvars.example terraform.tfvars   # bucket_name을 $bucket 값으로 바꾼다
terraform init -backend-config="bucket=$bucket"
terraform plan
terraform apply
```

계정에 GitHub OIDC 공급자가 이미 있어서 만들다 실패하면 `terraform.tfvars.example`에 `create_github_oidc_provider = false`를 넣고 다시 apply한다.

## 3. GenRank 키 넣기

키는 Terraform이나 저장소에 적지 않는다. 명령 기록에도 남지 않게 입력받아 넣는다.

```powershell
$key = Read-Host "GenRank API 키"
aws ssm put-parameter --name /wangnyeon/GENRANK_KEY --type SecureString --overwrite --value $key --region ap-northeast-2
Remove-Variable key
```

## 4. GitHub 저장소 변수

비밀값이 아니라서 Variables에 둔다 (Settings → Secrets and variables → Actions → Variables).

```powershell
gh variable set AWS_DEPLOY_ROLE_ARN --body (terraform output -raw deploy_role_arn)
gh variable set EC2_INSTANCE_ID --body (terraform output -raw instance_id)
```

## 5. 첫 배포

1. Actions → Deploy → Run workflow
2. 처음 올린 GHCR 이미지는 비공개라 EC2가 받지 못하고 실패한다. GitHub 프로필 → Packages → wangnyeon → Package settings → Change visibility → Public으로 바꾼다. (저장소가 공개라 이미지도 공개여도 된다. 비밀값은 이미지에 없다.)
3. 다시 Run workflow. 이후에는 main에 머지되고 Spring CI가 통과할 때마다 자동으로 배포된다.
4. `terraform output site_url`을 연다.

## 6. 인허가 데이터 옮기기 (처음 한 번)

로컬 DB의 자리·가게 데이터를 그대로 옮긴다. id가 같이 옮겨져서 공유 링크와 변천사 API의 id가 로컬과 같다.
앱이 한 번 떠서 Flyway가 테이블을 만든 뒤(5단계 뒤)에 한다.

```powershell
# 로컬에서
docker exec wangnyeon-db-1 pg_dump -U wangnyeon -d wangnyeon --data-only -t place -t store -Fc -f /tmp/seed.dump
docker cp wangnyeon-db-1:/tmp/seed.dump .\seed.dump
aws s3 cp .\seed.dump "s3://$bucket/seed/seed.dump"

# 서버 셸 (SSH 대신 Session Manager)
aws ssm start-session --target (terraform output -raw instance_id) --region ap-northeast-2
```

```bash
# 서버 안에서 (버킷 이름을 바꿔 넣는다)
aws s3 cp s3://wangnyeon-123456789012/seed/seed.dump /tmp/seed.dump --region ap-northeast-2
sudo docker cp /tmp/seed.dump wangnyeon-db-1:/tmp/seed.dump
sudo docker exec wangnyeon-db-1 pg_restore -U wangnyeon -d wangnyeon --data-only /tmp/seed.dump
# 다음에 들어올 id가 겹치지 않게 시퀀스를 맞춘다
sudo docker exec wangnyeon-db-1 psql -U wangnyeon -d wangnyeon -c "SELECT setval(pg_get_serial_sequence('place', 'id'), (SELECT max(id) FROM place)), setval(pg_get_serial_sequence('store', 'id'), (SELECT max(id) FROM store));"
```

`start-session`을 쓰려면 로컬에 [Session Manager 플러그인](https://docs.aws.amazon.com/systems-manager/latest/userguide/session-manager-working-with-install-plugin.html)이 있어야 한다. 새 PowerShell 창이면 1단계의 `$bucket`을 다시 정한다.

## 7. 백업에서 복원하기

백업은 복원해 봐야 쓸 수 있는지 안다. 운영 DB를 건드리지 않는 연습부터 한 번 해 둔다.

```bash
# 서버 안에서. 날짜와 버킷 이름을 바꿔 넣는다. 파일 이름은 한국 날짜다.
aws s3 ls s3://wangnyeon-123456789012/backups/ --region ap-northeast-2
aws s3 cp s3://wangnyeon-123456789012/backups/2027-01-02.dump /tmp/restore.dump --region ap-northeast-2
sudo docker cp /tmp/restore.dump wangnyeon-db-1:/tmp/restore.dump

# 연습: 임시 DB에 풀어 보고 지운다
sudo docker exec wangnyeon-db-1 createdb -U wangnyeon wangnyeon_restore_check
sudo docker exec wangnyeon-db-1 pg_restore -U wangnyeon -d wangnyeon_restore_check /tmp/restore.dump
sudo docker exec wangnyeon-db-1 psql -U wangnyeon -d wangnyeon_restore_check -c "SELECT (SELECT count(*) FROM place) AS places, (SELECT count(*) FROM store) AS stores, (SELECT count(*) FROM share) AS shares"
sudo docker exec wangnyeon-db-1 dropdb -U wangnyeon wangnyeon_restore_check

# 실제 복원: 앱을 멈추고 덤프 시점으로 되돌린다. 그 뒤에 생긴 공유 링크는 사라진다.
cd /opt/wangnyeon
sudo docker compose stop app
sudo docker exec wangnyeon-db-1 pg_restore -U wangnyeon -d wangnyeon --clean --if-exists --single-transaction /tmp/restore.dump
sudo docker compose start app
```

## 자주 쓰는 것

| 하고 싶은 것 | 방법 |
|---|---|
| 서버 셸 | `terraform output -raw session_manager` 명령 |
| 앱 로그 | 서버에서 `sudo docker compose -f /opt/wangnyeon/compose.yml logs -f app` |
| 백업 바로 하기 | 서버에서 `sudo systemctl start wangnyeon-backup` |
| 예전 버전으로 되돌리기 | Actions → Deploy → Run workflow → sha에 40자 커밋 해시 |
| 운영 DB 마이그레이션 기록 | 서버에서 `sudo docker exec wangnyeon-db-1 psql -U wangnyeon -d wangnyeon -c "SELECT version, checksum FROM flyway_schema_history"` |
| 전부 지우기 | `ec2.tf`의 `prevent_destroy`를 false로 바꾸고 `terraform destroy`. 버킷은 직접 비우고 지운다. |

## 비용을 줄인 선택

- 로드밸런서, NAT 게이트웨이, RDS를 쓰지 않는다. 비용 대부분이 EC2 한 대와 공인 IPv4 하나다.
- CloudFront 기본 주소를 써서 도메인과 인증서 비용이 없다.
- 비밀값은 SSM Parameter Store 표준 티어(무료)에 둔다. Secrets Manager는 비밀 하나마다 월 요금이 붙는다.
- 상태 잠금은 S3 `use_lockfile`로 해서 DynamoDB 테이블이 없다.
