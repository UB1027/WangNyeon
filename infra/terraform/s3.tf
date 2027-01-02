resource "aws_s3_bucket_public_access_block" "state" {
  bucket                  = var.bucket_name
  block_public_acls       = true
  block_public_policy     = true
  ignore_public_acls      = true
  restrict_public_buckets = true
}

resource "aws_s3_bucket_versioning" "state" {
  bucket = var.bucket_name
  versioning_configuration {
    status = "Enabled"
  }
}

resource "aws_s3_bucket_lifecycle_configuration" "state" {
  bucket     = var.bucket_name
  depends_on = [aws_s3_bucket_versioning.state]

  rule {
    id     = "expire-backups"
    status = "Enabled"
    filter {
      prefix = "backups/"
    }
    expiration {
      days = 14
    }
    noncurrent_version_expiration {
      noncurrent_days = 1
    }
  }

  rule {
    id     = "expire-old-state-versions"
    status = "Enabled"
    filter {
      prefix = "wangnyeon/"
    }
    noncurrent_version_expiration {
      noncurrent_days = 30
    }
  }
}
