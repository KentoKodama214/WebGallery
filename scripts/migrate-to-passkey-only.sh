#!/bin/bash
# パスキーのみのログインへの移行（PR #483）を、データを残したまま既存のデータベースへ適用するスクリプト
#
# 次の2つを行う
#   1. スキーマの移行（db/migration/20261231_passkey_only_login.sql）
#      パスキー関連の型・列・テーブルを追加し、common.account.password を削除する。何度実行してもよい
#   2. 既存アカウントへのリカバリーコードの発行
#      削除されておらず、パスキーもリカバリーコードも持たないアカウント（＝パスワードでしかログインできなかった
#      アカウント）ごとに、リカバリーコードを10個発行する。DBにはハッシュだけを保存し、平文は出力ファイルにだけ書く。
#      利用者は復旧画面（/recovery）でアカウントIDとこのコードを入力し、手元の端末にパスキーを登録してログインする
#
# 使い方
#   ローカル（docker compose の DB コンテナ。ホストに psql が不要）
#     ./scripts/migrate-to-passkey-only.sh --container web-gallery-db
#   リモート（ステージング・本番。ホストの psql で接続し、接続先は libpq の環境変数で指定する）
#     PGHOST=... PGPORT=5432 PGDATABASE=web_gallery PGUSER=... PGPASSWORD=... ./scripts/migrate-to-passkey-only.sh
#
# オプション
#   --container NAME  指定した Docker コンテナ内の psql で実行する
#   --output FILE     発行したリカバリーコード（平文）の出力先（既定: ./recovery-codes-YYYYmmddHHMMSS.csv）。既存のファイルは上書きしない
#   --yes             実行前の確認を省略する
#
# 【注意】
#   - 出力ファイルには平文のリカバリーコードが含まれる（パーミッション 600 で作成する）。
#     各利用者へ安全な経路で渡したら、ファイルを削除すること
#   - 一度コードを発行したアカウントには、再実行しても発行しない。出力ファイルを紛失した場合は、
#     そのアカウントの common.recovery_code の行を削除してから再実行する
set -euo pipefail
umask 077

cd "$(dirname "$0")/.."

MIGRATION_FILE="db/migration/20261231_passkey_only_login.sql"
# Consts.RECOVERY_CODE_ALPHABET・RECOVERY_CODE_LENGTH・RECOVERY_CODE_COUNT と同じ値にする
RECOVERY_CODE_ALPHABET="0123456789ABCDEFGHJKMNPQRSTVWXYZ"
RECOVERY_CODE_LENGTH=16
RECOVERY_CODE_COUNT=10

CONTAINER=""
OUTPUT_FILE="./recovery-codes-$(date +%Y%m%d%H%M%S).csv"
ASSUME_YES=false
while [ $# -gt 0 ]; do
  case "$1" in
    --container) CONTAINER="${2:?--container にはコンテナ名を指定してください}"; shift 2 ;;
    --output) OUTPUT_FILE="${2:?--output にはファイル名を指定してください}"; shift 2 ;;
    --yes) ASSUME_YES=true; shift ;;
    *) echo "不明な引数です: $1" >&2; exit 1 ;;
  esac
done

DB_NAME="${PGDATABASE:-web_gallery}"
DB_USER="${PGUSER:-postgres}"

for cmd in openssl od; do
  if ! command -v "$cmd" >/dev/null 2>&1; then
    echo "コマンド '$cmd' が見つかりません。インストールしてから再実行してください" >&2
    exit 1
  fi
done
if [ -n "$CONTAINER" ]; then
  if [ "$(docker inspect -f '{{.State.Running}}' "$CONTAINER" 2>/dev/null || true)" != "true" ]; then
    echo "コンテナ $CONTAINER が起動していません" >&2
    exit 1
  fi
  TARGET_LABEL="コンテナ $CONTAINER のデータベース $DB_NAME"
else
  if ! command -v psql >/dev/null 2>&1; then
    echo "psql が見つかりません。インストールするか、--container でDBコンテナを指定してください" >&2
    exit 1
  fi
  TARGET_LABEL="${PGHOST:-localhost}:${PGPORT:-5432} のデータベース $DB_NAME"
fi
if [ -e "$OUTPUT_FILE" ]; then
  echo "出力先 $OUTPUT_FILE は既に存在します。別のファイル名を --output で指定してください" >&2
  exit 1
fi

if [ "$ASSUME_YES" != true ]; then
  echo "対象: ${TARGET_LABEL}（ユーザー: ${DB_USER}）"
  echo "common.account.password を削除し、パスキー関連のスキーマを追加します。削除したパスワードは元に戻せません"
  read -r -p "実行する場合は yes と入力してください: " answer
  if [ "$answer" != "yes" ]; then
    echo "中止しました"
    exit 1
  fi
fi

# 標準入力のSQLをpsqlで実行する（-tA: 結果の値だけを出力する）
run_sql() {
  if [ -n "$CONTAINER" ]; then
    docker exec -i "$CONTAINER" psql -U "$DB_USER" -d "$DB_NAME" -v ON_ERROR_STOP=1 -q -tA "$@"
  else
    psql -d "$DB_NAME" -U "$DB_USER" -v ON_ERROR_STOP=1 -q -tA "$@"
  fi
}

TMP_DIR=$(mktemp -d)
CONTAINER_WORK_DIR=""
cleanup() {
  rm -rf "$TMP_DIR"
  if [ -n "$CONTAINER_WORK_DIR" ]; then
    docker exec "$CONTAINER" rm -rf "$CONTAINER_WORK_DIR" >/dev/null 2>&1 || true
  fi
}
trap cleanup EXIT

echo "1/2 スキーマを移行します"
if [ -n "$CONTAINER" ]; then
  # 移行SQLは \ir で db/common の定義ファイルを読み込むため、db/ の構成のままコンテナへ複製して実行する
  CONTAINER_WORK_DIR="/tmp/web-gallery-migration-$$"
  docker exec "$CONTAINER" mkdir -p "$CONTAINER_WORK_DIR"
  docker cp db/common "$CONTAINER:$CONTAINER_WORK_DIR/common"
  docker cp db/migration "$CONTAINER:$CONTAINER_WORK_DIR/migration"
  run_sql -f "$CONTAINER_WORK_DIR/migration/$(basename "$MIGRATION_FILE")" < /dev/null
else
  run_sql -f "$MIGRATION_FILE" < /dev/null
fi
echo "スキーマの移行が完了しました"

echo "2/2 パスキーもリカバリーコードも持たないアカウントへ、リカバリーコードを発行します"
TARGET_SQL="SELECT a.account_no || ',' || a.account_id FROM common.account a
WHERE a.is_deleted = false
  AND NOT EXISTS (SELECT 1 FROM common.passkey_credential p WHERE p.account_no = a.account_no)
  AND NOT EXISTS (SELECT 1 FROM common.recovery_code r WHERE r.account_no = a.account_no)
ORDER BY a.account_no;"
TARGETS=$(echo "$TARGET_SQL" | run_sql)
if [ -z "$TARGETS" ]; then
  echo "対象のアカウントはありません。移行を完了しました"
  exit 0
fi

# 32種類の文字から1文字ずつ選ぶ（乱数バイトの下位5ビット＝0〜31を使うため偏りはない）
generate_code() {
  local code="" byte
  for byte in $(od -An -tu1 -N"$RECOVERY_CODE_LENGTH" /dev/urandom); do
    code="${code}${RECOVERY_CODE_ALPHABET:$((byte & 31)):1}"
  done
  echo "$code"
}

# RecoveryCode#toHash と同じ（ハイフンを除き大文字に揃えた値のSHA-256の16進数）
hash_code() {
  printf '%s' "$1" | openssl dgst -sha256 -r | cut -d' ' -f1
}

# RecoveryCode#toDisplayString と同じ（4文字ごとにハイフンで区切る）
display_code() {
  echo "$1" | sed -E 's/(....)/\1-/g; s/-$//'
}

PLAIN_FILE="$TMP_DIR/plain.csv"
INSERT_FILE="$TMP_DIR/insert.sql"
{
  echo "INSERT INTO common.recovery_code (account_no, code_hash, created_by, created_at)"
  echo "SELECT v.account_no, v.code_hash, v.account_no, NOW() FROM (VALUES"
} > "$INSERT_FILE"
first=true
while IFS=, read -r account_no account_id; do
  line="$account_id"
  for _ in $(seq 1 "$RECOVERY_CODE_COUNT"); do
    code=$(generate_code)
    line="${line},$(display_code "$code")"
    if [ "$first" = true ]; then first=false; else echo "," >> "$INSERT_FILE"; fi
    printf "(%d::bigint, '%s')" "$account_no" "$(hash_code "$code")" >> "$INSERT_FILE"
  done
  echo "${account_no},${line}" >> "$PLAIN_FILE"
done <<< "$TARGETS"
# 抽出後に他の経路でパスキー・コードが登録されたアカウントには発行しない（同じ文の中で再確認する）
{
  echo ""
  echo ") AS v(account_no, code_hash)"
  echo "WHERE NOT EXISTS (SELECT 1 FROM common.passkey_credential p WHERE p.account_no = v.account_no)"
  echo "  AND NOT EXISTS (SELECT 1 FROM common.recovery_code r WHERE r.account_no = v.account_no)"
  echo "RETURNING account_no;"
} >> "$INSERT_FILE"

ISSUED_ACCOUNT_NOS=$(run_sql < "$INSERT_FILE" | sort -u)

{
  header="account_id"
  for i in $(seq 1 "$RECOVERY_CODE_COUNT"); do header="${header},recovery_code_${i}"; done
  echo "$header"
  while IFS=, read -r account_no rest; do
    if grep -qx "$account_no" <<< "$ISSUED_ACCOUNT_NOS"; then
      echo "$rest"
    fi
  done < "$PLAIN_FILE"
} > "$OUTPUT_FILE"
chmod 600 "$OUTPUT_FILE"

ISSUED_COUNT=$(grep -c . <<< "$ISSUED_ACCOUNT_NOS" || true)
echo "${ISSUED_COUNT}件のアカウントにリカバリーコードを発行しました"
echo "平文のコードは $OUTPUT_FILE に出力しました（パーミッション 600）。"
echo "各利用者へ安全な経路で渡し、復旧画面（/recovery）からパスキーを登録してもらってください。渡し終えたらファイルを削除してください"
