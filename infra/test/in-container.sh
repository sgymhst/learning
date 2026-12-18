#!/bin/bash
# boot-test.sh がコンテナの中で実行する。user_data を実行して、外から見える振る舞いを確かめる
set -uo pipefail

# 遅い回線でもパッケージの取得が打ち切られないようにする（このコンテナの中だけの設定）
printf 'minrate=1\ntimeout=300\nretries=10\n' >>/etc/dnf/dnf.conf

# コンテナの素のイメージには、EC2 の Amazon Linux にある道具の一部がない
dnf install -y -q shadow-utils openssl hostname procps-ng util-linux >/dev/null || exit 1
cp /work/stubs/aws /work/stubs/systemctl /usr/local/bin/
chmod 755 /usr/local/bin/aws /usr/local/bin/systemctl
cp -r /work/params /params
touch /swapfile # コンテナではスワップを作れないので、作成ずみに見せる

bash /work/user_data || { echo "FAIL: user_data が失敗した"; cat /var/log/user-data.log; exit 1; }

# デプロイ（画面と jar を置く）に相当する操作
cp -r /work/web/. /opt/schedule-app/web/
cp /work/app.jar /opt/schedule-app/app.jar
chown -R app:app /opt/schedule-app
chmod -R a+rX /opt/schedule-app/web
nginx || exit 1

start_app() { # $1: 起動スクリプト
  : >/tmp/app.log
  su -s /bin/bash app -c "$1" >/tmp/app.log 2>&1 &
  for _ in $(seq 1 90); do
    grep -q "Started " /tmp/app.log && return 0
    sleep 2
  done
  echo "FAIL: アプリが起動しない"
  tail -40 /tmp/app.log
  exit 1
}
stop_app() {
  pkill -f app.jar
  while pgrep -f app.jar >/dev/null; do sleep 1; done
}

failed=0
expect() { # $1: 項目名 $2: 期待値 $3: 実際の値
  if [ "$2" = "$3" ]; then
    echo "ok   $1 ($3)"
  else
    echo "FAIL $1: expected=$2 actual=$3"
    failed=1
  fi
}

CA=(--cacert /etc/nginx/tls/server.crt)
AUTH=(-u tester:local-test-pass-123)
B=https://127.0.0.1
JSON=(-H 'Content-Type: application/json')
SAME=(-H "Origin: $B")
code() { curl -s -o /dev/null -w '%{http_code}' "${CA[@]}" "$@"; }

start_app /usr/local/bin/schedule-app-run.sh

expect "合言葉なしの画面は拒否" 401 "$(code $B/)"
expect "合言葉なしの API は拒否" 401 "$(code $B/api/lists)"
expect "誤った合言葉は拒否" 401 "$(code -u tester:wrong $B/api/lists)"
expect "画面が開ける" 200 "$(code "${AUTH[@]}" $B/)"
js=$(curl -s "${CA[@]}" "${AUTH[@]}" $B/ | grep -o '/assets/[^"]*\.js' | head -1)
expect "JavaScript が正しい種類で配信される" "200 application/javascript" \
  "$(curl -s -o /dev/null -w '%{http_code} %{content_type}' "${CA[@]}" "${AUTH[@]}" "$B$js")"
expect "HTTP は HTTPS へ転送" "301 https://127.0.0.1/x" \
  "$(curl -s -o /dev/null -w '%{http_code} %{redirect_url}' http://127.0.0.1/x)"
expect "リストを作れる" 201 "$(code "${AUTH[@]}" "${JSON[@]}" "${SAME[@]}" -d '{"title":"boot-test-list"}' $B/api/lists)"
expect "カードを作れる" 201 "$(code "${AUTH[@]}" "${JSON[@]}" "${SAME[@]}" -d '{"title":"boot-test-card","memo":"m"}' $B/api/lists/1/cards)"
expect "別サイトからの書き込みは拒否" 403 \
  "$(code "${AUTH[@]}" "${JSON[@]}" -H 'Origin: https://evil.example' -d '{"title":"x"}' $B/api/lists)"
expect "8080 は外から届かない" 000 "$(curl -s -m 5 -o /dev/null -w '%{http_code}' "http://$(hostname -i):8080/api/lists")"
expect "htpasswd に平文の合言葉がない" 0 "$(grep -c local-test-pass /etc/nginx/htpasswd)"
expect "htpasswd の権限" "640 root:nginx" "$(stat -c '%a %U:%G' /etc/nginx/htpasswd)"
expect "秘密鍵の権限" "600" "$(stat -c '%a' /etc/nginx/tls/server.key)"

# 対照実験: forward-headers の指定を外すと、同じサイトからの書き込みも 403 になる
stop_app
sed '/SERVER_FORWARD_HEADERS_STRATEGY/d' /usr/local/bin/schedule-app-run.sh >/tmp/run-nofwd.sh
chmod 755 /tmp/run-nofwd.sh
start_app /tmp/run-nofwd.sh
expect "（対照）forward-headers なしでは書き込めない" 403 \
  "$(code "${AUTH[@]}" "${JSON[@]}" "${SAME[@]}" -d '{"title":"y"}' $B/api/lists)"

# 再起動しても、保存したデータが残る
stop_app
start_app /usr/local/bin/schedule-app-run.sh
lists=$(curl -s "${CA[@]}" "${AUTH[@]}" $B/api/lists)
expect "再起動後もリストが残る" 1 "$(grep -c boot-test-list <<<"$lists")"
expect "再起動後もカードが残る" 1 "$(grep -c boot-test-card <<<"$lists")"

exit $failed
