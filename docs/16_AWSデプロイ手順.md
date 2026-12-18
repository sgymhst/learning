# AWS デプロイ手順

シドニー (ap-southeast-2) に、スケジュール管理アプリを動かす手順です。
構成の説明は [infra/README.md](../infra/README.md) にあります。

**使うときだけ作って、終わったら消します。** 作ったままにすると月 $30 前後かかります（概算）。

## 1. 最初に 1 回だけ

1. 道具を入れる: AWS CLI、Terraform 1.11 以上、Java 21、Node.js、Session Manager plugin（SSH する場合）
2. AWS のアクセスキーを `schedule-app-key` という名前のプロファイルに設定する（`aws configure --profile schedule-app-key`）。キーはファイルやチャットに貼らない
3. tfstate の置き場を作り、2 つの設定ファイルを用意する

```powershell
$env:AWS_PROFILE = "schedule-app-key"
cd infra/bootstrap
terraform init
terraform apply                  # 出力された tfstate_bucket を控える

cd ../app
copy backend.hcl.example backend.hcl                 # バケット名を書く
copy terraform.tfvars.example terraform.tfvars       # 合言葉と allowed_cidr を書く
terraform init -backend-config=backend.hcl
```

`terraform.tfvars` の `allowed_cidr` は、この PC のグローバル IP に `/32` を付けた値です。
`backend.hcl` と `terraform.tfvars` はコミットしません。

## 2. 作る

```powershell
$env:AWS_PROFILE = "schedule-app-key"
cd infra/app
terraform plan       # 作られる内容を確認する
terraform apply      # 10 分前後。表示される site_url を控える
```

## 3. デプロイする

リポジトリの直下で実行します。

```powershell
.\scripts\deploy.ps1                      # 画面と API の両方
.\scripts\deploy.ps1 -Target frontend     # 画面だけ。API は止まらない
.\scripts\deploy.ps1 -Target backend      # API だけ。再起動の間（1〜2 分）は使えない
```

スクリプトは、ビルド（backend はテストも実行）→ S3 へアップロード → EC2 へ反映 → 応答の確認、の順に進めます。
失敗すると、そこで止まってエラーを表示します。

- ビルドに失敗したときは、何もアップロードしません。
- サーバーが取得に失敗したときは、古い画面と jar が残ります。
- 新しい jar でアプリが起動しないときは、**自動では元に戻りません**。直してから、もう一度デプロイします。

表示された URL をブラウザで開きます。証明書は自己署名なので警告が出ます。続けて、合言葉を入力します。

## 4. 困ったとき

| 症状 | 確かめること |
|---|---|
| URL につながらない | 回線の IP が変わっていないか（テザリングなどへの切り替えを含む）。`allowed_cidr` を直して `terraform apply`（変わるのは入口の許可だけ）。[infra/README.md](../infra/README.md) 第 9 章 |
| `terraform output ... not found` | `apply` が済んでいるか。`infra/app` で `init` 済みか |
| `could not send the command` | apply の直後なら数分待つ。続く場合は、EC2 が起動しているか確認する |
| `first boot script failed` | `.\infra\connect.ps1 "sudo tail -50 /var/log/user-data.log"` |
| `app did not answer` | 表示されたログを読む。`.\infra\connect.ps1 "sudo journalctl -u schedule-app -n 100"` |

## 5. 消す

データは消えます。残したい場合は、最終スナップショットの名前を控えます。

```powershell
cd infra/app
$v = @("-var", "db_deletion_protection=false", "-var", "db_final_snapshot_name=schedule-app-db-final-YYYYMMDD")
terraform apply @v
terraform destroy @v
```

`YYYYMMDD` は実行日に置き換えます。スナップショットが要らなければ、コンソールか
`aws rds delete-db-snapshot` で消します（残すと保管料がかかります）。`infra/bootstrap` は消しません。

スナップショットからの復元（`db_restore_snapshot`）は、まだ試していません。
