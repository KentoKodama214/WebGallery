-- パスキーのみのログインへの移行（PR #483）を、既存のデータベースへ適用する
--
-- db/init の初期化スクリプトはテーブルを DROP してから作り直すため、データを残したまま
-- 既存環境のスキーマを最新にする手段がない。このファイルは、PR #483 で追加・変更した
-- 型・列・テーブルだけを、既存のデータを消さずに適用する。
--
-- - 何度実行しても同じ結果になる（適用済みの変更は飛ばす）
-- - 全体を1つのトランザクションで実行し、途中で失敗した場合は何も変更しない
-- - psql のメタコマンド（\if・\ir）を使うため、psql から実行する
--   （通常は scripts/migrate-to-passkey-only.sh から実行する）
--
-- 既存アカウントへのリカバリーコードの発行は、平文のコードを利用者へ渡す必要があるため
-- このファイルでは行わず、scripts/migrate-to-passkey-only.sh が行う。

\set ON_ERROR_STOP on

BEGIN;

-- 定義ファイル先頭の DROP TABLE IF EXISTS が出す NOTICE（存在しないテーブルの削除）を抑止する
SET LOCAL client_min_messages = warning;

-- 型: ログイン方式・WebAuthnチャレンジの用途（db/common/common.type.sql と同じ定義）
DO $$
BEGIN
	IF NOT EXISTS (
		SELECT 1 FROM pg_type t JOIN pg_namespace n ON n.oid = t.typnamespace
		WHERE n.nspname = 'common' AND t.typname = 'login_method_enum'
	) THEN
		CREATE TYPE common.login_method_enum AS ENUM ('passkey', 'recovery_code');
	END IF;
	IF NOT EXISTS (
		SELECT 1 FROM pg_type t JOIN pg_namespace n ON n.oid = t.typnamespace
		WHERE n.nspname = 'common' AND t.typname = 'webauthn_challenge_purpose_enum'
	) THEN
		CREATE TYPE common.webauthn_challenge_purpose_enum AS ENUM ('registration', 'authentication', 'signup', 'reauthentication', 'recovery');
	END IF;
END
$$;
COMMENT ON TYPE common.login_method_enum IS 'ログイン方式を管理するEnum型: passkey(パスキー)、recovery_code(リカバリーコードによる復旧)';
COMMENT ON TYPE common.webauthn_challenge_purpose_enum IS 'WebAuthnチャレンジの用途を管理するEnum型: registration(パスキー追加登録)、authentication(パスキー認証)、signup(アカウント新規登録)、reauthentication(重要操作前の本人確認)、recovery(リカバリーコードによる復旧)';

-- 列: ログイン履歴のログイン方式（既存の履歴はパスワードによるものだが、値の追加はしないため既定値の passkey になる）
ALTER TABLE common.login_history
	ADD COLUMN IF NOT EXISTS login_method_kbn common.login_method_enum NOT NULL DEFAULT 'passkey';
COMMENT ON COLUMN common.login_history.login_method_kbn IS 'ログイン方式区分: passkey(パスキー)、recovery_code(リカバリーコードによる復旧)';

-- テーブル: 存在しない場合だけ、正本の定義ファイル（先頭の DROP TABLE IF EXISTS を含む）を実行する。
-- 外部キーの依存順（db/init/init-db.sh の SQL_FILES と同じ順序）
SELECT to_regclass('common.passkey_user_handle') IS NULL AS need_passkey_user_handle \gset
\if :need_passkey_user_handle
\ir ../common/passkey_user_handle.sql
\endif
SELECT to_regclass('common.passkey_credential') IS NULL AS need_passkey_credential \gset
\if :need_passkey_credential
\ir ../common/passkey_credential.sql
\endif
SELECT to_regclass('common.webauthn_challenge') IS NULL AS need_webauthn_challenge \gset
\if :need_webauthn_challenge
\ir ../common/webauthn_challenge.sql
\endif
SELECT to_regclass('common.recovery_code') IS NULL AS need_recovery_code \gset
\if :need_recovery_code
\ir ../common/recovery_code.sql
\endif

-- 列の削除: パスワード（パスワードによるログインは廃止した。残っていると NOT NULL 制約によりアカウントの新規登録が失敗する）
ALTER TABLE common.account DROP COLUMN IF EXISTS password;

COMMIT;
