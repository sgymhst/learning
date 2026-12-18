#!/bin/bash
# EC2 の起動スクリプト（infra/app/user_data.sh.tftpl）を、AWS を使わずにコンテナで実行して確かめる。
#
# 必要なもの: Docker、Terraform、ビルド済みの jar と画面
#   (cd backend && ./mvnw -B package -DskipTests)
#   (cd frontend && npm ci && npm run build)
# 実行: bash infra/test/boot-test.sh
#
# 確かめないもの: AWS 固有の部分（IAM の権限、SSM からの取得、systemd、スワップ、セキュリティグループ、RDS への TLS 接続）
set -euo pipefail

root=$(cd "$(dirname "$0")/../.." && pwd)
jar=$(ls "$root"/backend/target/backend-*.jar)
[ -f "$root/frontend/dist/index.html" ] || { echo "frontend/dist がありません" >&2; exit 1; }

work=$(mktemp -d)
net=boot-test-$$
app=$net-app
db=$net-db
cleanup() {
  docker rm -f "$app" "$db" >/dev/null 2>&1 || true
  docker network rm "$net" >/dev/null 2>&1 || true
  rm -rf "$work"
}
trap cleanup EXIT

# Terraform 本体と同じ templatefile で user_data を作る（provider も AWS の認証も要らない）
mkdir "$work/render" "$work/params"
cp "$root/infra/app/user_data.sh.tftpl" "$work/render/"
cat >"$work/render/main.tf" <<'TF'
output "user_data" {
  value = templatefile("${path.module}/user_data.sh.tftpl", {
    region    = "ap-southeast-2"
    prefix    = "/schedule-app"
    public_ip = "127.0.0.1"
  })
}
TF
(cd "$work/render" && terraform init -input=false >/dev/null && terraform apply -auto-approve -input=false >/dev/null &&
  terraform output -raw user_data >../user_data)

cp -r "$root/infra/test/in-container.sh" "$root/infra/test/stubs" "$work/"
cp -r "$root/frontend/dist" "$work/web"
cp "$jar" "$work/app.jar"
printf '%s' "jdbc:postgresql://$db:5432/trello_db" >"$work/params/db-url"
printf '%s' trello_user >"$work/params/db-username"
printf '%s' trello_pass >"$work/params/db-password"
printf '%s' tester >"$work/params/basic-auth-user"
printf '%s' local-test-pass-123 >"$work/params/basic-auth-password"

docker network create "$net" >/dev/null
docker run -d --name "$db" --network "$net" \
  -e POSTGRES_DB=trello_db -e POSTGRES_USER=trello_user -e POSTGRES_PASSWORD=trello_pass postgres:17 >/dev/null
for _ in $(seq 1 30); do
  # -h を付けて、初期化中の一時サーバー（ソケットのみ）を「起動済み」と数えないようにする
  docker exec "$db" pg_isready -q -h 127.0.0.1 -U trello_user -d trello_db && break
  sleep 2
done

docker run -d --name "$app" --network "$net" amazonlinux:2023 sleep infinity >/dev/null
# Git Bash がコンテナ内のパスを Windows のパスに書き換えないようにする
export MSYS_NO_PATHCONV=1
(cd "$work" && docker cp . "$app:/work")
docker exec "$app" bash /work/in-container.sh
