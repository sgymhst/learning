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

### 3. フロントエンド起動

```bash
cd frontend
npm install
npm run dev
```

`http://localhost:5173` でアプリが起動する。  
Vite のプロキシ設定によりバックエンドへのリクエストは自動で転送される。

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
