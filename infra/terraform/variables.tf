variable "region" {
  description = "EC2와 S3를 둘 리전"
  type        = string
  default     = "ap-northeast-2"
}

variable "bucket_name" {
  description = "Terraform 상태와 DB 백업을 함께 두는 S3 버킷."
  type        = string
}

variable "github_repository" {
  description = "배포 역할을 맡길 GitHub 저장소 (대소문자까지 같게)"
  type        = string
  default     = "UB1027/WangNyeon"
}

variable "instance_type" {
  description = "앱과 PostgreSQL을 같이 올린다. arm64(Graviton) 인스턴스여야 한다."
  type        = string
  default     = "t4g.small"
}

variable "create_github_oidc_provider" {
  description = "계정에 GitHub OIDC 공급자가 이미 있으면 false"
  type        = bool
  default     = true
}
