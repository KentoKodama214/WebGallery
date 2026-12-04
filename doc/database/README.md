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
| 7 | common | inquiry_mst | お問い合わせマスタ |
| 8 | common | inquiry_reply_mst | お問い合わせ返信マスタ |
| 9 | photo | photo_mst | 写真マスタ |
| 10 | photo | photo_tag_mst | 写真タグマスタ |
| 11 | photo | photo_favorite | 写真お気に入り |
| 12 | photo | photo_list_filter_log | 写真一覧絞り込みログ |
| 13 | photo | photo_view_log | 写真詳細閲覧ログ |
| 14 | photo | photo_moderation_log | 写真モデレーションログ |
| 15 | photo | portfolio_mst | ポートフォリオマスタ |
| 16 | photo | portfolio_photo | ポートフォリオ写真 |
| 17 | photo | portfolio_tag_mst | ポートフォリオタグマスタ |
| 18 | photo | portfolio_view_log | ポートフォリオ閲覧ログ |
| 19 | photo | frame_template_mst | 額縁テンプレートマスタ |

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
10. `photo/photo.type.sql` - カスタム型定義
11. `photo/photo_mst.sql` - 写真マスタテーブル
12. `photo/photo_tag_mst.sql` - 写真タグマスタテーブル
13. `photo/photo_favorite.sql` - 写真お気に入りテーブル
14. `photo/photo_list_filter_log.sql` - 写真一覧絞り込みログテーブル
15. `photo/photo_view_log.sql` - 写真詳細閲覧ログテーブル
16. `photo/photo_moderation_log.sql` - 写真モデレーションログテーブル
17. `photo/portfolio_mst.sql` - ポートフォリオマスタテーブル
18. `photo/portfolio_photo.sql` - ポートフォリオ写真テーブル
19. `photo/portfolio_tag_mst.sql` - ポートフォリオタグマスタテーブル
20. `photo/portfolio_view_log.sql` - ポートフォリオ閲覧ログテーブル
21. `photo/frame_template_mst.sql` - 額縁テンプレートマスタテーブル
22. `photo/portfolio_reader.sql` - portfolio-api 用の読み取り専用ロール `portfolio_reader`（表示に必要なテーブル・列の SELECT のみを付与）と、地図型で表示する撮影場所のビュー `photo.portfolio_photo_location`（位置情報を公開している、公開中の地図型のポートフォリオに設定された写真の緯度・経度・表示名だけを返す）
