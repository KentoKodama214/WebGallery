# WebGallery データベース定義書

## 概要

WebGalleryはPostgreSQLを使用し、以下の2つのスキーマで構成されています。

| スキーマ | 用途 |
|----------|------|
| `common` | アカウント管理、区分マスタ、ロケーションマスタ |
| `photo`  | 写真メタデータ、タグ、お気に入り、ポートフォリオ |

## ドキュメント一覧

- テーブル定義・ER図: SchemaSpyで自動生成（[commonスキーマ](./common/index.html) / [photoスキーマ](./photo/index.html)）
- [データ辞書](./data-dictionary.md)

SchemaSpyドキュメントの生成方法:

```bash
docker compose up -d
docker compose --profile docs run --rm schemaspy
```

## カスタム型

### common スキーマ

| 型名 | 値 | 説明 |
|------|----|------|
| `common.sex_enum` | `man`, `woman`, `none` | 性別区分 |
| `common.authority_enum` | `mini-user`, `normal-user`, `special-user`, `administrator` | 権限区分 |
| `common.inquiry_status_enum` | `unreplied`, `replied`, `withdrawn` | お問い合わせステータス区分 |
| `common.login_method_enum` | `passkey`, `recovery_code` | ログイン方式区分 |
| `common.webauthn_challenge_purpose_enum` | `registration`, `authentication`, `signup`, `reauthentication`, `recovery` | WebAuthnチャレンジの用途区分 |

### photo スキーマ

| 型名 | 値 | 説明 |
|------|----|------|
| `photo.direction_enum` | `vertical`, `horizontal`, `square`, `none` | 写真の向き |
| `photo.sort_photo_enum` | `photo_at`, `favorite`, `season` | 写真一覧の並び順 |
| `photo.portfolio_template_enum` | `feature`, `grid`, `frame` | ポートフォリオのテンプレート |
| `photo.portfolio_status_enum` | `draft`, `published` | ポートフォリオの公開状態 |

## テーブル一覧

| No | スキーマ | テーブル名 | 説明 |
|----|----------|------------|------|
| 1 | common | account | アカウント |
| 2 | common | account_authority | アカウント権限 |
| 3 | common | kbn_mst | 区分マスタ |
| 4 | common | location_mst | ロケーションマスタ |
| 5 | common | refresh_token | リフレッシュトークン |
| 6 | common | login_history | ログイン履歴 |
| 7 | common | passkey_user_handle | パスキーユーザーハンドル |
| 8 | common | passkey_credential | パスキー |
| 9 | common | webauthn_challenge | WebAuthnチャレンジ |
| 10 | common | recovery_code | リカバリーコード |
| 11 | common | inquiry_mst | お問い合わせマスタ |
| 12 | common | inquiry_reply_mst | お問い合わせ返信マスタ |
| 13 | photo | photo_mst | 写真マスタ |
| 14 | photo | photo_tag_mst | 写真タグマスタ |
| 15 | photo | photo_favorite | 写真お気に入り |
| 16 | photo | photo_list_filter_log | 写真一覧絞り込みログ |
| 17 | photo | photo_view_log | 写真詳細閲覧ログ |
| 18 | photo | photo_moderation_log | 写真モデレーションログ |
| 19 | photo | portfolio_mst | ポートフォリオマスタ |
| 20 | photo | portfolio_photo | ポートフォリオ写真 |
| 21 | photo | portfolio_tag_mst | ポートフォリオタグマスタ |
| 22 | photo | portfolio_view_log | ポートフォリオ閲覧ログ |
| 23 | photo | frame_template_mst | 額縁テンプレートマスタ |

## DB初期化

データベースの初期化は `db/init/init-db.sh` によって以下の順序で実行されます。

1. `common/common.type.sql` - カスタム型定義
2. `common/account.sql` - アカウントテーブル
3. `common/inquiry_mst.sql` - お問い合わせマスタテーブル
4. `common/inquiry_reply_mst.sql` - お問い合わせ返信マスタテーブル
5. `common/account_authority.sql` - アカウント権限テーブル
6. `common/kbn_mst.sql` - 区分マスタテーブル
7. `common/location_mst.sql` - ロケーションマスタテーブル
8. `common/refresh_token.sql` - リフレッシュトークンテーブル
9. `common/login_history.sql` - ログイン履歴テーブル
10. `common/passkey_user_handle.sql` - パスキーユーザーハンドルテーブル
11. `common/passkey_credential.sql` - パスキーテーブル
12. `common/webauthn_challenge.sql` - WebAuthnチャレンジテーブル
13. `common/recovery_code.sql` - リカバリーコードテーブル
14. `photo/photo.type.sql` - カスタム型定義
15. `photo/photo_mst.sql` - 写真マスタテーブル
16. `photo/photo_tag_mst.sql` - 写真タグマスタテーブル
17. `photo/photo_favorite.sql` - 写真お気に入りテーブル
18. `photo/photo_list_filter_log.sql` - 写真一覧絞り込みログテーブル
19. `photo/photo_view_log.sql` - 写真詳細閲覧ログテーブル
20. `photo/photo_moderation_log.sql` - 写真モデレーションログテーブル
21. `photo/portfolio_mst.sql` - ポートフォリオマスタテーブル
22. `photo/portfolio_photo.sql` - ポートフォリオ写真テーブル
23. `photo/portfolio_tag_mst.sql` - ポートフォリオタグマスタテーブル
24. `photo/portfolio_view_log.sql` - ポートフォリオ閲覧ログテーブル
25. `photo/frame_template_mst.sql` - 額縁テンプレートマスタテーブル
26. `photo/portfolio_reader.sql` - portfolio-api 用の読み取り専用ロール `portfolio_reader`（表示に必要なテーブル・列の SELECT のみを付与）と、地図型で表示する撮影場所のビュー `photo.portfolio_photo_location`（位置情報を公開している、公開中の地図型のポートフォリオに設定された写真の緯度・経度・表示名だけを返す）

## 既存環境の移行

`db/init` の初期化スクリプトは各テーブルを DROP してから作り直すため、データを残したまま既存環境のスキーマを更新する用途には使えない。
データを残す必要がある環境（ステージング・本番、ローカルの永続ボリューム）でスキーマを変更するリリースを適用する場合は、`db/migration/` の移行 SQL を使う。

| 移行 SQL | 対象のリリース | 内容 |
|----------|----------------|------|
| `migration/20261231_passkey_only_login.sql` | パスキーのみのログインへの移行（PR #483） | 型 `common.login_method_enum`・`common.webauthn_challenge_purpose_enum`、列 `common.login_history.login_method_kbn`、テーブル `common.passkey_user_handle`・`common.passkey_credential`・`common.webauthn_challenge`・`common.recovery_code` を追加し、`common.account.password` を削除する |

### パスキーのみのログインへの移行

`common.account.password` が残ったままでは、`NOT NULL` 制約によりアカウントの新規登録が失敗する。また、既存のアカウントはパスキーもリカバリーコードも持たないため、そのままではログインも復旧もできない。
新しいバージョンの gallery-api をデプロイする前に、次のスクリプトで移行する。

```bash
# ローカル（docker compose の DB コンテナ内の psql で実行する）
just db-migrate-passkey-only

# ステージング・本番（ホストの psql で接続する。接続先は libpq の環境変数で指定する）
PGHOST=... PGPORT=5432 PGDATABASE=web_gallery PGUSER=... PGPASSWORD=... ./scripts/migrate-to-passkey-only.sh
```

- スキーマの移行は1つのトランザクションで行い、何度実行してもよい（適用済みの変更は飛ばす）
- 削除されておらず、パスキーもリカバリーコードも持たないアカウントごとに、リカバリーコードを10個発行する。DB にはハッシュだけを保存し、平文は出力ファイル（既定 `./recovery-codes-YYYYmmddHHMMSS.csv`、パーミッション 600）にだけ書く
- 運用者は、出力ファイルのコードを各利用者へ安全な経路で渡し、渡し終えたらファイルを削除する。利用者は復旧画面（`/recovery`）でアカウントIDとコードを入力し、手元の端末にパスキーを登録してログインする
- 一度コードを発行したアカウントには、再実行しても発行しない。出力ファイルを紛失した場合は、そのアカウントの `common.recovery_code` の行を削除してから再実行する
- 既存のログイン履歴の `login_method_kbn` は既定値の `passkey` になる（移行前の履歴は実際にはパスワードによるログイン）
