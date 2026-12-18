output "site_url" {
  description = "画面の URL（許可した IP からのみ。合言葉が必要。証明書は自己署名）"
  value       = "https://${aws_eip.app.public_ip}"
}

output "artifacts_bucket" {
  description = "jar と画面ファイルの置き場（deploy.ps1 が使う）"
  value       = aws_s3_bucket.artifacts.bucket
}

output "instance_id" {
  description = "EC2 の ID（Session Manager・再起動の指示に使う）"
  value       = aws_instance.app.id
}

output "db_endpoint" {
  description = "RDS の接続先（外部からは接続できない）"
  value       = aws_db_instance.main.address
}
