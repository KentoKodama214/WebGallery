#!/bin/bash

# データベース、ユーザー、パスワードを指定
DATABASE=${POSTGRES_DB:-"web_gallery_test"}
USER=${POSTGRES_USER:-"postgres"}
PW=${POSTGRES_PASSWORD:-"postgres"}

# 作成するスキーマ名
SCHEMA1="common"
SCHEMA2="photo"

# psqlコマンドでパスワード入力を省略するために環境変数を利用
export PGPASSWORD="$PW"

echo "Running initialization scripts for $DATABASE..."

# PostgreSQLにスキーマを作成
psql -U $USER -d $DATABASE -c "CREATE SCHEMA IF NOT EXISTS $SCHEMA1;"
psql -U $USER -d $DATABASE -c "CREATE SCHEMA IF NOT EXISTS $SCHEMA2;"

# 依存関係を考慮した実行順序でSQLファイルを実行
SQL_FILES=(
  # commonスキーマ: 型定義 → テーブル定義（外部キー依存順）
  "common/common.type.sql"
  "common/account.sql"
  "common/inquiry_mst.sql"
  "common/inquiry_reply_mst.sql"
  "common/account_authority.sql"
  "common/kbn_mst.sql"
  "common/location_mst.sql"
  "common/refresh_token.sql"
  "common/login_history.sql"
  "common/passkey_user_handle.sql"
  "common/passkey_credential.sql"
  "common/webauthn_challenge.sql"
  "common/recovery_code.sql"
  # photoスキーマ: 型定義 → テーブル定義（外部キー依存順）
  "photo/photo.type.sql"
  "photo/photo_mst.sql"
  "photo/photo_tag_mst.sql"
  "photo/photo_favorite.sql"
  "photo/photo_list_filter_log.sql"
  "photo/photo_view_log.sql"
  "photo/photo_moderation_log.sql"
  "photo/portfolio_mst.sql"
  "photo/portfolio_photo.sql"
  "photo/portfolio_tag_mst.sql"
  "photo/portfolio_view_log.sql"
  "photo/frame_template_mst.sql"
  # 読み取り専用ロール（参照するテーブルの作成後に権限を付与する）
  "photo/portfolio_reader.sql"
)

for f in "${SQL_FILES[@]}"; do
  filepath="/docker-entrypoint-initdb.d/$f"
  if [ -e "$filepath" ]; then
    echo "Executing $filepath on $DATABASE"
    psql -U "$USER" -d "$DATABASE" -f "$filepath"
  fi
done

# 終了後、環境変数を消す場合
unset PW

echo "Initialization complete for $DATABASE."
