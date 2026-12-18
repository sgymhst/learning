# tfstate（Terraform が「何を作ったか」を覚えておく台帳）を置く S3 バケットを作る。
# 最初に 1 回だけ実行する。この台帳自身は、まだ置き場が無いので手元（infra/bootstrap/terraform.tfstate）に
# 保存される。ファイルは .gitignore 済みで、消さずに残しておくこと。

terraform {
  required_version = ">= 1.11"

  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "~> 6.0"
    }
  }
}

variable "region" {
  type    = string
  default = "ap-southeast-2"
}

provider "aws" {
  region = var.region

  default_tags {
    tags = {
      Project   = "schedule-app"
      ManagedBy = "terraform"
    }
  }
}

data "aws_caller_identity" "current" {}

locals {
  # バケット名は世界中で一意。アカウント ID を付けて重複を避ける
  bucket_name = "schedule-app-tfstate-${data.aws_caller_identity.current.account_id}"
}

resource "aws_s3_bucket" "tfstate" {
  bucket = local.bucket_name

  # 台帳を誤って消さないための保護。消すときは、この行を変えて apply してから destroy する
  lifecycle {
    prevent_destroy = true
  }
}

# 台帳が壊れても 1 つ前に戻せるよう、過去の版を残す
resource "aws_s3_bucket_versioning" "tfstate" {
  bucket = aws_s3_bucket.tfstate.id

  versioning_configuration {
    status = "Enabled"
  }
}

resource "aws_s3_bucket_server_side_encryption_configuration" "tfstate" {
  bucket = aws_s3_bucket.tfstate.id

  rule {
    apply_server_side_encryption_by_default {
      sse_algorithm = "AES256"
    }
  }
}

# 台帳には秘密に近い値が入る。インターネットからは絶対に見えないようにする
resource "aws_s3_bucket_public_access_block" "tfstate" {
  bucket = aws_s3_bucket.tfstate.id

  block_public_acls       = true
  block_public_policy     = true
  ignore_public_acls      = true
  restrict_public_buckets = true
}

# HTTPS 以外での通信を拒否する
resource "aws_s3_bucket_policy" "tfstate_tls_only" {
  bucket = aws_s3_bucket.tfstate.id

  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [{
      Sid       = "DenyInsecureTransport"
      Effect    = "Deny"
      Principal = "*"
      Action    = "s3:*"
      Resource = [
        aws_s3_bucket.tfstate.arn,
        "${aws_s3_bucket.tfstate.arn}/*",
      ]
      Condition = {
        Bool = { "aws:SecureTransport" = "false" }
      }
    }]
  })

  depends_on = [aws_s3_bucket_public_access_block.tfstate]
}

output "tfstate_bucket" {
  description = "infra/app の backend.hcl に書くバケット名"
  value       = aws_s3_bucket.tfstate.bucket
}
