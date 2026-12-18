terraform {
  required_version = ">= 1.11"

  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "~> 6.0"
    }
    random = {
      source  = "hashicorp/random"
      version = "~> 3.7"
    }
  }

  # tfstate は infra/bootstrap で作った S3 バケットに置く。
  # バケット名はアカウント ID を含むため、コードには書かず terraform init の -backend-config で渡す:
  #   terraform init -backend-config=backend.hcl
  # 認証は環境変数 AWS_PROFILE のプロファイルが使われる。
  backend "s3" {
    key          = "schedule-app/terraform.tfstate"
    region       = "ap-southeast-2"
    encrypt      = true
    use_lockfile = true
  }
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
data "aws_availability_zones" "available" {
  state = "available"
}
