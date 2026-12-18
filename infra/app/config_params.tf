# アプリとサーバーが起動時に読む設定を SSM Parameter Store に置く。
# EC2 の user_data に直接書かないのは、値を変えたときにサーバーが作り直しになるのを避けるため。

locals {
  ssm_prefix = "/${var.name}"
}

resource "aws_ssm_parameter" "db_url" {
  name  = "${local.ssm_prefix}/db-url"
  type  = "String"
  value = "jdbc:postgresql://${aws_db_instance.main.address}:${aws_db_instance.main.port}/${aws_db_instance.main.db_name}?sslmode=require"
}

resource "aws_ssm_parameter" "db_username" {
  name  = "${local.ssm_prefix}/db-username"
  type  = "String"
  value = aws_db_instance.main.username
}

resource "aws_ssm_parameter" "db_password" {
  name = "${local.ssm_prefix}/db-password"
  type = "SecureString"

  value_wo         = ephemeral.random_password.db.result
  value_wo_version = var.db_password_version
}

# 画面を開くときの合言葉。Nginx の設定を作るスクリプトが読む
resource "aws_ssm_parameter" "basic_auth_user" {
  name  = "${local.ssm_prefix}/basic-auth-user"
  type  = "String"
  value = var.basic_auth_user
}

resource "aws_ssm_parameter" "basic_auth_password" {
  name  = "${local.ssm_prefix}/basic-auth-password"
  type  = "SecureString"
  value = var.basic_auth_password
}
