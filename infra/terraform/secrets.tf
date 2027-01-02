resource "random_password" "db" {
  length  = 32
  special = false
}

resource "random_password" "origin_secret" {
  length  = 48
  special = false
}

resource "aws_ssm_parameter" "db_password" {
  name  = "/wangnyeon/DB_PASSWORD"
  type  = "SecureString"
  value = random_password.db.result
}

resource "aws_ssm_parameter" "origin_secret" {
  name  = "/wangnyeon/ORIGIN_SECRET"
  type  = "SecureString"
  value = random_password.origin_secret.result
}

resource "aws_ssm_parameter" "genrank_key" {
  name  = "/wangnyeon/GENRANK_KEY"
  type  = "SecureString"
  value = "CHANGE_ME"

  lifecycle {
    ignore_changes = [value]
  }
}

# deploy.sh가 DB 백업 스크립트를 설치할 때 읽는다. 비밀값은 아니다.
resource "aws_ssm_parameter" "backup_bucket" {
  name  = "/wangnyeon/BACKUP_BUCKET"
  type  = "String"
  value = var.bucket_name
}
