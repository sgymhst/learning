variable "region" {
  description = "AWS リージョン。このアカウントのプロジェクトはシドニー固定"
  type        = string
  default     = "ap-southeast-2"
}

variable "name" {
  description = "リソース名の接頭辞"
  type        = string
  default     = "schedule-app"
}

variable "instance_type" {
  description = "API サーバー（EC2）の種類。t3.micro は無料プランの対象"
  type        = string
  default     = "t3.micro"
}

variable "db_instance_class" {
  description = "RDS の種類"
  type        = string
  default     = "db.t4g.micro"
}

variable "db_allocated_storage" {
  description = "RDS のディスク容量（GB）"
  type        = number
  default     = 20
}

variable "db_backup_retention_days" {
  description = "RDS の自動バックアップの保持日数。無料プランでは上限がある可能性があり、apply で拒否されたら 1 にする"
  type        = number
  default     = 1
}

variable "db_deletion_protection" {
  description = "true の間は RDS を削除できない。destroy するときは false にして apply してから行う"
  type        = bool
  default     = true
}

variable "db_password_version" {
  description = "DB パスワードを作り直したいときだけ 1 つ増やす。tfstate にパスワードを残さないための仕組み"
  type        = number
  default     = 1
}

variable "db_restore_snapshot" {
  description = "前回 destroy したときの最終スナップショット名。指定するとそこから DB を復元する。空なら、空の DB を新しく作る"
  type        = string
  default     = ""

  validation {
    condition     = var.db_restore_snapshot == "" || can(regex("^[a-zA-Z][a-zA-Z0-9]*(-[a-zA-Z0-9]+)*$", var.db_restore_snapshot))
    error_message = "スナップショット名は、英字で始まり、英数字とハイフン（連続・末尾は不可）だけで書いてください。"
  }
}

variable "db_final_snapshot_name" {
  description = "destroy のときに残す最終スナップショットの名前。同じ名前が既にあると destroy が失敗するので、destroy の前に日付入りの名前（例: schedule-app-db-final-20261215）に変えて apply する"
  type        = string
  default     = "schedule-app-db-final"

  validation {
    condition     = can(regex("^[a-zA-Z][a-zA-Z0-9]*(-[a-zA-Z0-9]+)*$", var.db_final_snapshot_name))
    error_message = "スナップショット名は、英字で始まり、英数字とハイフン（連続・末尾は不可）だけで書いてください。"
  }
}

variable "allowed_cidr" {
  description = "サーバーへのアクセスを許可する IP。この PC の IPv4 を /32 で 1 つだけ書く（例: 203.0.113.5/32）。回線の IP が変わったら書き換えて apply し直す"
  type        = string

  validation {
    condition     = can(cidrnetmask(var.allowed_cidr)) && endswith(var.allowed_cidr, "/32")
    error_message = "IPv4 アドレスを /32 付きで 1 つだけ指定してください（例: 203.0.113.5/32）。"
  }
}

variable "basic_auth_user" {
  description = "画面を開くときの合言葉（ユーザー名）"
  type        = string
}

variable "basic_auth_password" {
  description = "画面を開くときの合言葉（パスワード）。terraform.tfvars に書き、コミットしない"
  type        = string
  sensitive   = true

  validation {
    condition     = length(var.basic_auth_password) >= 12
    error_message = "合言葉は 12 文字以上にしてください。"
  }
}
