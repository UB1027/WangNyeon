output "site_url" {
  description = "공모전에 낼 배포 주소"
  value       = "https://${aws_cloudfront_distribution.site.domain_name}"
}

output "instance_id" {
  description = "GitHub 저장소 변수 EC2_INSTANCE_ID에 넣는다"
  value       = aws_instance.app.id
}

output "deploy_role_arn" {
  description = "GitHub 저장소 변수 AWS_DEPLOY_ROLE_ARN에 넣는다"
  value       = aws_iam_role.deploy.arn
}

output "session_manager" {
  description = "서버 셸 접속 (SSH 대신)"
  value       = "aws ssm start-session --target ${aws_instance.app.id} --region ${var.region}"
}
