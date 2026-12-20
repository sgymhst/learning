# EC2 が /schedule-app/ 以外の SSM パラメータを読めないようにしていることを確かめる(#97)。
# AmazonSSMManagedInstanceCore が GetParameter を "*" に許可するので、明示的な Deny が要る。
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

  mock_data "aws_caller_identity" {
    defaults = {
      account_id = "123456789012"
    }
  }
}

mock_provider "random" {}

variables {
  allowed_cidr        = "203.0.113.5/32"
  basic_auth_user     = "test-user"
  basic_auth_password = "test-password-123"
}

run "other_parameters_are_denied" {
  command = plan

  assert {
    condition = anytrue([
      for s in data.aws_iam_policy_document.app.statement :
      s.effect == "Deny"
      && length(setsubtract(["ssm:GetParameter", "ssm:GetParameters", "ssm:GetParametersByPath", "ssm:GetParameterHistory"], s.actions)) == 0
      && toset(s.not_resources) == toset(["arn:aws:ssm:ap-southeast-2:123456789012:parameter/schedule-app/*"])
    ])
    error_message = "自分の接頭辞以外のパラメータ取得を Deny する文がない"
  }
}
