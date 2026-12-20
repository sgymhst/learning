# infra: Terraform 構成ガイド

シドニー (ap-southeast-2) に、スケジュール管理アプリの実行環境を作るための Terraform です。
**学習用・個人利用**を前提に、AWS 無料プランのクレジット（約 $120、期限 2027-06-12）の範囲で収まるように組んであります。
運用は「**使うときだけ作って、終わったら `terraform destroy` で消す**」と決めています。

> 図は Mermaid で書いてあります。GitHub 上ではそのまま表示されます。

---

## 1. 全体図

```mermaid
flowchart LR
    user["ブラウザ<br/>（許可した IP 1 つだけ）"]

    subgraph vpc["VPC 10.0.0.0/16（シドニー）"]
        subgraph pub["公開サブネット 10.0.0.0/24"]
            subgraph ec2["EC2 t3.micro / 固定 IP (EIP)"]
                nginx["Nginx<br/>HTTPS・Basic 認証<br/>画面の配信・/api の転送"]
                app["Spring Boot<br/>127.0.0.1:8080"]
            end
        end
        subgraph priv["非公開サブネット ×2"]
            rds[("RDS PostgreSQL 17")]
        end
    end

    s3[("S3 artifacts（非公開）<br/>jar と画面ファイル")]
    ssm["SSM Parameter Store<br/>DB 接続情報・合言葉"]

    user -->|"https://固定IP"| nginx
    nginx --> app
    app -->|"5432"| rds
    ec2 -.->|"起動時に設定を読む"| ssm
    ec2 -.->|"デプロイで取得"| s3
```

- 入口は EC2 の 1 か所だけです。画面と API が同じ URL になるので、ブラウザ側のコード（`fetch('/api/...')`）は変えません。
- 独自ドメインは使わないため、証明書は**自己署名**です。ブラウザの警告は自分で許可します。
- RDS はインターネットから届かない非公開サブネットに置きます。
- NAT Gateway は作りません（月 $40 前後かかるため）。

## 2. ファイルの役割

| ファイル | 内容 |
|---|---|
| `bootstrap/main.tf` | tfstate 用 S3 バケット（暗号化・版管理・公開禁止・HTTPS のみ・`prevent_destroy`） |
| `app/versions.tf` | Terraform と provider の版、tfstate の保存先 |
| `app/variables.tf` | 変更できる設定値 |
| `app/network.tf` | VPC、公開 1 + 非公開 2 サブネット（非公開が 2 つなのは RDS の仕様） |
| `app/server.tf` | EC2、セキュリティグループ、IAM ロール、固定 IP、artifacts バケット |
| `app/user_data.sh.tftpl` | EC2 の初回起動スクリプト（Java・Nginx・証明書・起動設定） |
| `app/database.tf` | RDS と、その入口の制限、復元と最終スナップショット |
| `app/config_params.tf` | SSM パラメータ 5 つ |
| `app/outputs.tf` | apply 後に表示される値（URL、インスタンス ID など） |
| `connect.ps1` | SSM 経由で EC2 に SSH する（22 番は閉じたまま） |
| `test/` | 起動スクリプトをコンテナで実行するテスト（第 7 章） |

## 3. 守りの層

1. セキュリティグループ：EC2 の 80 / 443 は `allowed_cidr`（IP 1 つ）からだけ
2. Nginx：Basic 認証。80 番は HTTPS へ転送するだけ
3. Spring Boot は `127.0.0.1` で待ち受けるので、8080 は外から届かない
4. セキュリティグループ：RDS は EC2 からの 5432 だけ（公開もしない）

そのほか：EC2 は IMDSv2 必須・ディスク暗号化・22 番は閉じる。EC2 の権限は artifacts の読み取り、`/schedule-app/*` のパラメータの読み取り、Session Manager だけ（Session Manager 用の管理ポリシーは全パラメータの読み取りを許すので、`/schedule-app/*` 以外は Deny している）。DB パスワードは tfstate に残しません。

## 4. 使い方

認証は `AWS_PROFILE` で渡します。`apply` と `destroy` の前には、必ず `plan` の内容を確認します。

```powershell
$env:AWS_PROFILE = "schedule-app-key"

# 最初の 1 回だけ：tfstate の置き場を作る
cd infra/bootstrap
terraform init
terraform apply                  # 出力された tfstate_bucket を控える

# 本体
cd ../app
copy backend.hcl.example backend.hcl                 # バケット名を書く
copy terraform.tfvars.example terraform.tfvars       # 合言葉と allowed_cidr を書く
terraform init -backend-config=backend.hcl
terraform plan
terraform apply                  # 10 分前後
```

- `terraform.tfvars` には `allowed_cidr = "自分のIP/32"` も書きます。
- `backend.hcl` と `terraform.tfvars` は `.gitignore` 済みです。リポジトリは公開なので、コミットしません。
- `infra/bootstrap/terraform.tfstate` は手元にしかありません。消さないでください。
- **`apply` だけではアプリは入りません。** jar と画面の配置は別の作業です（次の章）。
- 固定 IP と証明書は、作り直すたびに変わります。
- 起動スクリプトを変えても、既存の EC2 では実行し直されません。`terraform apply -replace=aws_instance.app` で作り直します。
- 新しい AMI が出ても、`apply` では EC2 を作り直しません。AMI を更新するときも `terraform apply -replace=aws_instance.app` を使います。作り直した後は jar と画面が空なので、`scripts/deploy.ps1` で配置し直します。

## 5. アプリの配置

`scripts/deploy.ps1` で、ビルドから EC2 への反映まで行います。画面だけ・API だけの更新もできます。
手順は [AWS デプロイ手順](../docs/16_AWSデプロイ手順.md) を見てください。

## 6. 消すとき

1. `terraform apply -var db_deletion_protection=false -var db_final_snapshot_name=schedule-app-db-final-<日付>`
2. `terraform destroy`（同じ `-var` を付ける）
3. スナップショットが要らなければ消す（残すと保管料がかかる）。自動スナップショットは数分遅れて消えます
4. `infra/bootstrap` は消さない

次に作るときに中身を戻すには、`db_restore_snapshot` にスナップショット名を指定します。**この復元はまだ一度も試していません。** 実データを入れる前に確かめます。

## 7. テスト

| 確認 | コマンド | AWS |
|---|---|---|
| 書式と文法 | `terraform fmt -check -recursive infra` と `terraform validate`（CI で実行） | 使わない |
| 起動スクリプト | `bash infra/test/boot-test.sh`（CI で実行。要 Docker と、ビルド済みの jar・画面） | 使わない |
| AMI が変わっても EC2 を作り直さないこと | `terraform -chdir=infra/app test`（CI で実行。mock provider） | 使わない |

起動テストは、認証・画面の配信・HTTPS への転送・書き込みと再起動後の保持・8080 が閉じていること・ファイル権限を確かめます。

**このテストで分からないもの:** IAM の権限、SSM からの取得、systemd での起動、スワップ、セキュリティグループ、RDS への TLS 接続。ここは実際の apply で確認します。

## 8. 費用（目安）

公開されている料金からの概算です。実際の金額は、AWS の請求画面で確認してください。

| リソース | 出しっぱなしの月額の目安 |
|---|---|
| RDS db.t4g.micro + ストレージ 20GB | $18 前後 |
| EC2 t3.micro + ディスク 16GB | $12 前後 |
| 公開 IPv4（EIP） | $3.6 前後 |
| S3 / SSM | ほぼ $0 |
| **合計** | **$30 前後**（1 時間あたり $0.04 ほど） |

予算アラート（$1）は設定済みです。

## 9. つながらないとき

回線によっては、**宛先ごとに送信元 IP が違う**ことがあります。「自分の IP」を調べるサイトの値と、EC2 に届く値が一致しない場合は、80 番を一時的に広く開けて Nginx のアクセスログで送信元を確かめ、すぐに閉じます。分かった値を `allowed_cidr` に書いて apply し直します。

## 10. 割り切っていること

| 割り切り | 理由 | 本番なら |
|---|---|---|
| 自己署名証明書 | 独自ドメインが要らない | ドメインと正式な証明書 |
| EC2 が 1 台、RDS が単一 AZ | 費用を抑える | 冗長化する |
| Basic 認証の合言葉が 1 つ | 小さく作れる | 認証サービス |
| 合言葉が tfstate に残る | 学習の範囲を絞る | Secrets Manager など |
