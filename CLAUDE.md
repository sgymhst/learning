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

## 7. コードを書くときの判断基準

第1〜6節は**手続き**のルール。この節は**中身**のルール。
手続きを守っていても検証が抜けた変更は通ってしまうため、完成の判断基準を明示する。

**見た目や体裁を根拠にコードを書かない。機能的に問題がないかを最優先する。**
これは品質チェックや修正だけでなく、**新機能を作る最初の段階から適用する。**

### 7-1. 完成の判断

- **画面ができていることを「機能ができている」として報告しない。** 表示は動作の保証ではない。
  入力したデータが保存され、再読み込みで残り、意図した見た目になるところまで確かめる。
- **実装を始める前に、どう検証するかを決める。** 検証方法が決まらない機能は、完成の判断もできない。
- **自分で実行して確かめた事実と、確認を依頼したことは、報告で必ず分けて書く。**
  自分で動かせない領域（ブラウザ操作など）があるなら「未実施」と明記する。省略しない。
- **「確認できた」を検証の完了として扱わない。** それは確認の依頼に対する返答であって、
  検証を済ませた証拠ではない。

### 7-2. テストと変更の単位

- **振る舞いを変える変更は、同じPRの中でテストまで入れる。**
  後続Issueに先送りすると、正しさを確認しないまま変更を重ねることになる。
- 先送りする場合は、**なぜそのPRで書けないのかを明示して判断を仰ぐ。** 黙って先送りしない。
- 説明の丁寧さは動作の保証ではない。PR本文の体裁を整える前に、
  その変更が壊していないことを確かめる手段を用意する。
- 新しく書いたテストが本当に何かを守っているかは、**修正をrevertしてテストが落ちることを一度確認する**
  以外に知る方法がない。重要な回帰テストでは意図的に試す。

### 7-3. 優先順位

- **機能的な欠陥の修正を、整形・リネーム・「動作変更なし」のリファクタより先に置く。**
- 指摘するときも、見た目や好みの問題と機能的な欠陥を混ぜない。重大度を分けて書く。
- 表面的に問題ないと見えても、機能的な懸念が残っているなら伝える。

---

## 8. 禁止事項まとめ

### 手続き（第1〜6節）

- [ ] Issueなしで作業を開始しない
- [ ] masterブランチで直接コミットしない
- [ ] `git push origin master` を実行しない
- [ ] ブランチ名のルールを逸脱しない
- [ ] PRなしでmasterにマージしない

### 中身（第7節）

- [ ] 画面の表示だけを根拠に「できた」と報告しない
- [ ] 振る舞いを変える変更のテストを、黙って後続Issueに先送りしない
- [ ] 自分で確かめた事実と、確認を依頼したことを混ぜて報告しない
- [ ] 整形やリファクタを、機能的な欠陥の修正より先に置かない
