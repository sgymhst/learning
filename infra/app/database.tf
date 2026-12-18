# DB パスワードは「一時的な値（ephemeral）」として作り、RDS と SSM に渡す。
# tfstate にも plan にも保存されない。アプリは起動時に SSM から読む（server.tf）。
ephemeral "random_password" "db" {
  length  = 32
  special = false
}

resource "aws_security_group" "db" {
  name_prefix = "${var.name}-db-"
  description = "RDS: PostgreSQL from the API server only"
  vpc_id      = aws_vpc.main.id

  lifecycle {
    create_before_destroy = true
  }
}

resource "aws_vpc_security_group_ingress_rule" "db_from_app" {
  security_group_id            = aws_security_group.db.id
  referenced_security_group_id = aws_security_group.app.id
  ip_protocol                  = "tcp"
  from_port                    = 5432
  to_port                      = 5432
  description                  = "PostgreSQL from the API server"
}

resource "aws_db_subnet_group" "main" {
  name       = var.name
  subnet_ids = aws_subnet.private[*].id
}

locals {
  # 前回の最終スナップショットから復元するか。復元のときは、版・DB 名・ユーザー名はスナップショットの値を引き継ぐ
  # （自動のマイナーバージョンアップで版が上がっていると、古い版を指定した復元は失敗するため、指定しない）
  restoring = var.db_restore_snapshot != ""
}

resource "aws_db_instance" "main" {
  identifier = "${var.name}-db"

  engine         = "postgres"
  engine_version = local.restoring ? null : "17.12"
  instance_class = var.db_instance_class

  allocated_storage = var.db_allocated_storage
  storage_type      = "gp3"
  storage_encrypted = true

  snapshot_identifier = local.restoring ? var.db_restore_snapshot : null

  db_name  = local.restoring ? null : "trello_db"
  username = local.restoring ? null : "trello_user"

  # tfstate に残らない書き込み専用のパスワード。変えたいときは db_password_version を増やす
  password_wo         = ephemeral.random_password.db.result
  password_wo_version = var.db_password_version

  db_subnet_group_name   = aws_db_subnet_group.main.name
  vpc_security_group_ids = [aws_security_group.db.id]
  publicly_accessible    = false
  multi_az               = false

  backup_retention_period = var.db_backup_retention_days
  deletion_protection     = var.db_deletion_protection

  # 削除するときも、最後の状態をスナップショットとして残す。名前は変数で、destroy の前に日付入りに変えて apply する
  skip_final_snapshot       = false
  final_snapshot_identifier = var.db_final_snapshot_name

  auto_minor_version_upgrade = true

  lifecycle {
    # マイナーバージョンは AWS が自動で上げるため、差分として扱わない。
    # snapshot_identifier は作成時にしか使わない。変数を変えても DB が作り直し（データ消失）にならないよう無視する
    ignore_changes = [engine_version, snapshot_identifier]
  }
}
