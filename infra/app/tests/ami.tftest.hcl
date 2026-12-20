# 新しい AMI が出ても EC2 が作り直されないことを確かめる(#96)。
# mock provider を使うので AWS には接続せず、何も作らない: terraform test

mock_provider "aws" {
  mock_data "aws_iam_policy_document" {
    defaults = {
      json = "{\"Version\":\"2012-10-17\",\"Statement\":[]}"
    }
  }

  mock_data "aws_availability_zones" {
    defaults = {
      names = ["ap-southeast-2a", "ap-southeast-2b"]
    }
  }
}

mock_provider "random" {}

variables {
  allowed_cidr        = "203.0.113.5/32"
  basic_auth_user     = "test-user"
  basic_auth_password = "test-password-123"
}

run "create" {
  override_data {
    target = data.aws_ssm_parameter.al2023_ami
    values = {
      value = "ami-old00000000000000"
    }
  }

  assert {
    condition     = aws_instance.app.ami == "ami-old00000000000000"
    error_message = "最初の作成では、その時点の AMI を使うこと"
  }
}

run "newer_ami_is_ignored" {
  command = plan

  override_data {
    target = data.aws_ssm_parameter.al2023_ami
    values = {
      value = "ami-new00000000000000"
    }
  }

  assert {
    condition     = aws_instance.app.ami == "ami-old00000000000000"
    error_message = "AMI が新しくなっただけで EC2 の AMI が変わる(作り直される)"
  }
}
