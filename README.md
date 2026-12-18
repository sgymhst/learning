# スケジュール管理アプリ

Trello を参考にした、カードベース UI のスケジュール管理 Web アプリ。  
「リスト（カテゴリ列）」の中に「カード（タスク）」を配置し、ドラッグ&ドロップで状態を管理できる。

> 本プロジェクトは、アプリ開発の実務フロー（要件定義 → 設計 → 実装 → テスト）を体験することも目的としている。

---

## 技術スタック

| レイヤー | 技術 | バージョン |
|---|---|---|
| フロントエンド | React | 19.3.1 |
| ビルドツール | Vite | 8.4.0 |
| D&D ライブラリ | SortableJS / react-sortablejs | 1.15.7 / 6.1.4 |
| Linter | oxlint | 1.94.0 |
| バックエンド | Java / Spring Boot | Java 21 / Spring Boot 4.1.1 |
| ORM | Spring Data JPA（Hibernate） | — |
| データベース | PostgreSQL | 17 |
| API 通信 | REST（JSON） | — |

---

## ディレクトリ構成

```
.
├── frontend/          # React + Vite フロントエンド
├── backend/           # Spring Boot バックエンド
├── docs/              # 要件定義書・設計ドキュメント
├── infra/             # AWS の環境を作る Terraform（bootstrap / app / test）
├── scripts/           # AWS へのデプロイスクリプト
├── docker-compose.yml # PostgreSQL 環境
└── CLAUDE.md          # Claude Code 開発ルール
```

---

## ローカル環境のセットアップ

### 前提条件

- Node.js（最新 LTS）
- Java 21
- Docker / Docker Compose

### 1. データベース起動

```bash
docker compose up -d
```

PostgreSQL が `localhost:5432` で起動する。

### 2. バックエンド起動

```bash
cd backend
./mvnw spring-boot:run
```

`http://localhost:8080` で API が起動する。

#### 設定とプロファイル

何も指定しなければ `dev` プロファイルで起動し、ローカルの PostgreSQL（`docker-compose.yml`）に接続する。接続情報とエラー詳細の出力は `application-dev.properties` にある。

`dev` 以外（本番など）で起動する場合は、プロファイルを明示し、DB 接続情報を環境変数で渡す。`application.properties` にパスワードは書かれていない。

```bash
SPRING_PROFILES_ACTIVE=prod \
DB_URL=jdbc:postgresql://<host>:5432/<db> \
DB_USERNAME=<user> \
DB_PASSWORD=<password> \
./mvnw spring-boot:run
```

`DB_URL` / `DB_USERNAME` / `DB_PASSWORD` の**3つとも必要**。足りないと起動に失敗する。このとき Spring は未解決の `${DB_URL}` をそのまま文字列として使うため、エラーに `${DB_URL}` や `${DB_USERNAME}` という名前が出る。それが足りない環境変数。

`dev` ファイルのパスワードはローカルの使い捨て DB 用で、`docker-compose.yml` と同じ値。

### 3. フロントエンド起動

```bash
cd frontend
npm install
npm run dev
```

`http://localhost:5173` でアプリが起動する。  
Vite のプロキシ設定によりバックエンドへのリクエストは自動で転送される。

### テストの実行

```bash
# バックエンド（インメモリの H2 を使うため、DB の起動は不要）
cd backend
./mvnw test

# 静的解析（SpotBugs）とカバレッジ計測（JaCoCo）も走らせる。CI はこちらを実行する
#   カバレッジ: backend/target/site/jacoco/index.html
#   SpotBugs: 現時点では指摘があってもビルドは落ちない（failOnError=false）。結果はコンソールに出る
./mvnw verify

# フロントエンド（DB・バックエンドの起動は不要。lint は警告 1 件でも失敗する）
cd frontend
npm test
npm run lint
```

---

## データのバックアップと復元

**本アプリの削除は物理削除で、取り消せない。** カードを削除すると `cards` の行が消え、リストを削除すると所属カードも CASCADE ですべて消える。アプリにもDBにも復元機能は無い。

試行錯誤でデータを失いたくない場合は、作業前にバックアップを取っておく。

### バックアップ

```bash
docker exec trello_db pg_dump -U trello_user trello_db > backup.sql
```

日付を付けておくと管理しやすい。

```bash
docker exec trello_db pg_dump -U trello_user trello_db > backup-$(date +%Y%m%d).sql
```

### 復元

既存のテーブルを作り直してから流し込む。**現在のデータは失われる**ので注意。

```bash
docker exec trello_db psql -U trello_user -d trello_db -c "DROP SCHEMA public CASCADE; CREATE SCHEMA public;"
docker exec -i trello_db psql -U trello_user -d trello_db < backup.sql
```

いきなり上書きするのが不安なら、別DBに復元して中身を確認できる。

```bash
docker exec trello_db psql -U trello_user -d postgres -c "CREATE DATABASE restore_check OWNER trello_user;"
docker exec -i trello_db psql -U trello_user -d restore_check < backup.sql
docker exec trello_db psql -U trello_user -d restore_check -c "select count(*) from cards;"
```

確認が済んだら削除する。

```bash
docker exec trello_db psql -U trello_user -d postgres -c "DROP DATABASE restore_check;"
```

### 注意: ボリュームは復元手段ではない

`docker-compose.yml` の名前付きボリューム `postgres_data` は、**コンテナを削除してもデータが残る**ための仕組み。`docker compose down` しても中身は保持される。

ただしこれは**削除された行を取り戻すものではない**。混同しやすいので注意。行を戻せるのは上記のバックアップだけ。

なお `docker compose down -v` は `-v` でボリュームごと破棄するため、全データが消える。

---

## AWS の実行環境

シドニー (ap-southeast-2) に、Terraform で作る。使うときだけ作り、終わったら消す。

```mermaid
flowchart LR
    user["ブラウザ<br/>（許可した IP のみ）"] -->|HTTPS| nginx
    subgraph ec2["EC2 t3.micro"]
        nginx["Nginx<br/>Basic 認証・画面の配信"] -->|"/api/*"| app["Spring Boot"]
    end
    app -->|5432| rds[("RDS PostgreSQL 17<br/>非公開")]
```

| 項目 | 内容 |
|---|---|
| 入口 | EC2 の固定 IP。許可した IP 1 つから、自己署名の HTTPS と Basic 認証で入る |
| DB | RDS db.t4g.micro（インターネットに非公開） |
| デプロイ | `scripts/deploy.ps1`（S3 経由で配置し、SSM で反映） |

- 構成図・ディレクトリ構成・設定値の一覧: [インフラ構成](docs/17_インフラ構成.md)
- 作る・デプロイする・消す手順: [AWS デプロイ手順](docs/16_AWSデプロイ手順.md)

---

## ドキュメント

詳細は [`docs/`](docs/) ディレクトリを参照。

| ドキュメント | 内容 |
|---|---|
| [要件定義書](docs/要件定義書.md) | プロジェクト概要・機能要件・技術スタック |
| [機能要件](docs/04_機能要件.md) | 実装する機能の一覧と優先度 |
| [データ要件](docs/07_データ要件.md) | データ構造・API エンドポイント |
| [画面一覧](docs/06_画面一覧.md) | 画面構成・ワイヤーフレーム |
| [開発メモ](docs/13_開発メモ.md) | 実装中の気づき・メモ |
| [AWS デプロイ手順](docs/16_AWSデプロイ手順.md) | AWS に環境を作り、デプロイして、消すまで |
| [インフラ構成](docs/17_インフラ構成.md) | AWS の構成図・ディレクトリ構成・設定値 |
