# API サーバー（EC2）。SSH は開けず、操作は Session Manager（ブラウザ不要、aws ssm start-session）で行う。

data "aws_ssm_parameter" "al2023_ami" {
  name = "/aws/service/ami-amazon-linux-latest/al2023-ami-kernel-default-x86_64"
}

resource "aws_security_group" "app" {
  name_prefix = "${var.name}-app-"
  description = "EC2: HTTPS and HTTP from one allowed IP only"
  vpc_id      = aws_vpc.main.id

  lifecycle {
    create_before_destroy = true
  }
}

# 入口は allowed_cidr（この PC の IP 1 つ）だけ。443 が本体で、80 は 443 への転送用
resource "aws_vpc_security_group_ingress_rule" "app_https" {
  security_group_id = aws_security_group.app.id
  cidr_ipv4         = var.allowed_cidr
  ip_protocol       = "tcp"
  from_port         = 443
  to_port           = 443
  description       = "HTTPS from the allowed PC"
}

resource "aws_vpc_security_group_ingress_rule" "app_http" {
  security_group_id = aws_security_group.app.id
  cidr_ipv4         = var.allowed_cidr
  ip_protocol       = "tcp"
  from_port         = 80
  to_port           = 80
  description       = "HTTP (redirect to HTTPS) from the allowed PC"
}

# パッケージの取得、SSM、DB への接続のため、外向きは全部許可する
resource "aws_vpc_security_group_egress_rule" "app_all_out" {
  security_group_id = aws_security_group.app.id
  cidr_ipv4         = "0.0.0.0/0"
  ip_protocol       = "-1"
  description       = "All outbound"
}

# --- jar と画面ファイルを置く非公開バケット。EC2 はここからダウンロードするだけ
resource "aws_s3_bucket" "artifacts" {
  bucket        = "${var.name}-artifacts-${data.aws_caller_identity.current.account_id}"
  force_destroy = true
}

resource "aws_s3_bucket_public_access_block" "artifacts" {
  bucket = aws_s3_bucket.artifacts.id

  block_public_acls       = true
  block_public_policy     = true
  ignore_public_acls      = true
  restrict_public_buckets = true
}

# --- EC2 に付ける権限（最小限）
data "aws_iam_policy_document" "ec2_assume" {
  statement {
    actions = ["sts:AssumeRole"]

    principals {
      type        = "Service"
      identifiers = ["ec2.amazonaws.com"]
    }
  }
}

resource "aws_iam_role" "app" {
  name               = "${var.name}-app"
  assume_role_policy = data.aws_iam_policy_document.ec2_assume.json
}

resource "aws_iam_role_policy_attachment" "app_ssm" {
  role       = aws_iam_role.app.name
  policy_arn = "arn:aws:iam::aws:policy/AmazonSSMManagedInstanceCore"
}

data "aws_iam_policy_document" "app" {
  statement {
    sid       = "ReadArtifacts"
    actions   = ["s3:GetObject"]
    resources = ["${aws_s3_bucket.artifacts.arn}/*"]
  }

  # aws s3 sync（画面ファイルの取得）には一覧の権限が要る
  statement {
    sid       = "ListArtifacts"
    actions   = ["s3:ListBucket"]
    resources = [aws_s3_bucket.artifacts.arn]
  }

  statement {
    sid       = "ReadOwnParameters"
    actions   = ["ssm:GetParameter"]
    resources = ["arn:aws:ssm:${var.region}:${data.aws_caller_identity.current.account_id}:parameter${local.ssm_prefix}/*"]
  }

  # AmazonSSMManagedInstanceCore は GetParameter を "*" に許可する。上の Allow を絞るだけでは
  # 効かないので、自分の接頭辞以外は明示的に拒否する(Deny は Allow より優先される)(#97)
  statement {
    sid           = "DenyOtherParameters"
    effect        = "Deny"
    actions       = ["ssm:GetParameter", "ssm:GetParameters", "ssm:GetParametersByPath", "ssm:GetParameterHistory"]
    not_resources = ["arn:aws:ssm:${var.region}:${data.aws_caller_identity.current.account_id}:parameter${local.ssm_prefix}/*"]
  }
}

resource "aws_iam_role_policy" "app" {
  name   = "read-artifacts-and-parameters"
  role   = aws_iam_role.app.id
  policy = data.aws_iam_policy_document.app.json
}

resource "aws_iam_instance_profile" "app" {
  name = "${var.name}-app"
  role = aws_iam_role.app.name
}

resource "aws_instance" "app" {
  ami                    = data.aws_ssm_parameter.al2023_ami.value
  instance_type          = var.instance_type
  subnet_id              = aws_subnet.public.id
  vpc_security_group_ids = [aws_security_group.app.id]
  iam_instance_profile   = aws_iam_instance_profile.app.name

  # 起動直後にパッケージを取得するための一時的な公開 IP。後で固定 IP に置き換わる
  associate_public_ip_address = true

  # 認証情報の盗用対策（IMDSv2 必須）
  metadata_options {
    http_tokens                 = "required"
    http_put_response_hop_limit = 1
  }

  root_block_device {
    volume_type = "gp3"
    volume_size = 16
    encrypted   = true
  }

  user_data = templatefile("${path.module}/user_data.sh.tftpl", {
    region    = var.region
    prefix    = local.ssm_prefix
    public_ip = aws_eip.app.public_ip
  })

  tags = { Name = "${var.name}-app" }

  # 起動スクリプトが読む設定値が先に存在するようにする
  depends_on = [
    aws_ssm_parameter.basic_auth_user,
    aws_ssm_parameter.basic_auth_password,
    aws_ssm_parameter.db_url,
    aws_ssm_parameter.db_username,
    aws_ssm_parameter.db_password,
    aws_iam_role_policy.app,
    aws_iam_role_policy_attachment.app_ssm,
    aws_route_table_association.public,
  ]

  # AMI は「最新版」を引いているので、AWS が新しい AMI を出すと値が変わる。
  # 無関係な apply で EC2 が作り直され、配置した jar と画面が消えないようにする。
  # AMI を更新するときは -replace=aws_instance.app で明示的に作り直す(#96)。
  lifecycle {
    ignore_changes = [ami]
  }
}

# 止めて起動し直しても変わらない固定 IP。ブラウザで開く宛先になる
resource "aws_eip" "app" {
  domain = "vpc"

  tags = { Name = var.name }

  depends_on = [aws_internet_gateway.main]
}

resource "aws_eip_association" "app" {
  instance_id   = aws_instance.app.id
  allocation_id = aws_eip.app.id
}
