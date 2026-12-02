# フロントエンド

React + Vite で構築したスケジュール管理アプリのフロントエンド。

## 技術スタック

| ライブラリ | バージョン | 用途 |
|---|---|---|
| React | 19.3.1 | UI コンポーネント |
| Vite | 8.4.0 | ビルドツール・開発サーバー |
| react-sortablejs | 6.1.4 | ドラッグ&ドロップ |
| SortableJS | 1.15.7 | react-sortablejs の依存 |
| oxlint | 1.94.0 | Linter |

## 開発コマンド

```bash
# 依存インストール
npm install

# 開発サーバー起動（http://localhost:5173）
npm run dev

# ビルド
npm run build

# Lint
npm run lint
```

## プロキシ設定

`vite.config.js` にてバックエンド（`http://localhost:8080`）へのプロキシを設定済み。  
`/api` プレフィックスのリクエストは自動でバックエンドへ転送される。
