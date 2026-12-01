# Claude Code 開発ルール

このファイルはClaude Codeが必ず守るルールを定義します。

---

## 1. Issue-firstワークフロー（必須）

**いかなる作業も、GitHubのIssueを作成してから開始する。**

```
# Issue作成コマンド
gh issue create --title "タイトル" --label "feature" --body "..."
```

Issueなしで作業を始めることは禁止。

---

## 2. ブランチ命名規則（必須）

| タイプ | 用途 | 例 |
|---|---|---|
| `feature` | 新機能の追加 | `feature/issue-5-card-crud` |
| `fix` | バグ修正 | `fix/issue-12-card-delete-error` |
| `docs` | ドキュメントのみの変更 | `docs/issue-3-add-readme` |
| `refactor` | 動作変更なしのコード整理 | `refactor/issue-8-service-layer` |
| `chore` | ビルド・設定・依存関係など | `chore/issue-10-update-dependencies` |
| `test` | テストの追加・修正 | `test/issue-15-card-service-test` |

**フォーマット:** `{type}/issue-{issue番号}-{kebab-case-の説明}`

```
# ブランチ作成コマンド（例: Issue #5 の feature ブランチ）
git checkout -b feature/issue-5-card-crud
```

---

## 3. masterへの直接コミット・プッシュ禁止（絶対）

```
# 禁止
git push origin master
git commit ... (masterブランチ上で)

# 正しい手順
git checkout -b feature/issue-X-description
# ... 作業 ...
git push origin feature/issue-X-description
gh pr create ...
```

masterブランチ上での`git commit`や`git push origin master`は実行しない。

---

## 4. Issue・コミットメッセージ規則

**Conventional Commits形式（スコープ必須）:**

```
{type}({scope}): {変更内容の要約（日本語可）}
```

| タイプ | 意味 |
|---|---|
| `feat` | 新機能 |
| `fix` | バグ修正 |
| `docs` | ドキュメント |
| `refactor` | リファクタリング |
| `test` | テスト |
| `chore` | ビルド・設定変更 |

| スコープ | 対象領域 |
|---|---|
| `frontend` | HTML / CSS / JavaScript |
| `backend` | Spring Boot API |
| `docs` | ドキュメント類 |
| `config` | 設定・インフラ・CI |

**例:**
```
feat(frontend): カード作成フォームを実装
fix(backend): カード削除時にリストが更新されないバグを修正
docs(docs): APIエンドポイント一覧をREADMEに追記
chore(config): GitHubワークフロールールを追加
```

---

## 5. プルリクエスト規則

- PRタイトルはコミットメッセージ規則に従う
- PRの本文には必ず対応IssueをCloseする記述を含める

```
Closes #5
```

- PRはmasterブランチへのマージを目的とする
- PRを作成したら`gh pr view --web`でURLを共有する

---

## 6. 作業フロー（全体）

```
1. gh issue create                            # Issueを作成
2. git checkout -b feature/issue-{N}-{name}  # ブランチ作成
3. コード変更
4. git add {ファイル}
5. git commit -m "feat: ..."
6. git push origin feature/issue-{N}-{name}
7. gh pr create                               # PRを作成 (Closes #N を本文に含める)
8. （レビュー・マージはGitHub上で実施）
9. git checkout master                        # masterに戻る
10. git pull origin master                    # masterを最新に更新
11. git branch -d feature/issue-{N}-{name}   # ローカルブランチを削除
12. git push origin --delete feature/issue-{N}-{name}  # リモートブランチを削除
```

---

## 7. 禁止事項まとめ

- [ ] Issueなしで作業を開始しない
- [ ] masterブランチで直接コミットしない
- [ ] `git push origin master` を実行しない
- [ ] ブランチ名のルールを逸脱しない
- [ ] PRなしでmasterにマージしない
