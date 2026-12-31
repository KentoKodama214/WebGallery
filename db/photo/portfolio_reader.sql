/* Create Role */
-- 公開ページ向けのポートフォリオ表示API（portfolio-api。Go）が接続する読み取り専用ロール。
-- 書き込みは Java のバックエンドだけが行うため、表示に必要なテーブル・列の SELECT だけを許可する。
-- ロールはクラスタ単位のため、既に存在する場合は作成しない（権限の付与は毎回やり直す）。
-- パスワードはローカル開発・テスト用の値。本番では別の値で作成・変更すること。
DO $$
BEGIN
	IF NOT EXISTS (SELECT FROM pg_roles WHERE rolname = 'portfolio_reader') THEN
		CREATE ROLE portfolio_reader LOGIN PASSWORD 'portfolio_reader';
	END IF;
END
$$;


/* Grant Privileges */
GRANT USAGE ON SCHEMA common, photo TO portfolio_reader;

-- アカウントIDからアカウント番号を引くためだけに使う（アカウント名・生年月日等の個人情報の列は読ませない）
GRANT SELECT (account_no, account_id) ON common.account TO portfolio_reader;

-- 写真は表示に必要な列だけを読ませる（撮影場所等の非公開になりうる情報の列は読ませない）
GRANT SELECT (account_no, photo_no, is_deleted, is_hidden_by_admin, image_file_path, photo_japanese_title, photo_english_title, direction_kbn, photo_at, caption)
	ON photo.photo_mst TO portfolio_reader;

GRANT SELECT ON photo.portfolio_mst, photo.portfolio_photo, photo.portfolio_tag_mst TO portfolio_reader;


/* Create Views */
-- 地図型のポートフォリオで地図にピンを立てるための、写真の撮影場所（緯度・経度・表示名）。
-- 撮影場所は所有者が非公開にしうる情報のため、portfolio_reader には location_mst・is_location_public の列を直接読ませず、
-- このビュー（所有者の権限で実行される）経由で、次をすべて満たす写真の撮影場所だけを読ませる。
--   ・位置情報を公開している（is_location_public = true）
--   ・未削除で、管理者により非公開にされていない
--   ・公開中の地図型のポートフォリオに設定されている
-- 住所（address）・管理名（management_name）は返さない。
CREATE OR REPLACE VIEW photo.portfolio_photo_location AS
	SELECT
		ph.account_no,
		ph.photo_no,
		lm.latitude,
		lm.longitude,
		lm.display_name
	FROM photo.photo_mst ph
	INNER JOIN common.location_mst lm
		ON lm.account_no = ph.account_no
		AND lm.location_no = ph.location_no
		AND lm.is_deleted = false
	WHERE ph.is_location_public = true
		AND ph.is_deleted = false
		AND ph.is_hidden_by_admin = false
		AND EXISTS (
			SELECT 1
			FROM photo.portfolio_photo pp
			INNER JOIN photo.portfolio_mst pm
				ON pm.account_no = pp.account_no
				AND pm.portfolio_no = pp.portfolio_no
			WHERE pp.account_no = ph.account_no
				AND pp.photo_no = ph.photo_no
				AND pm.template_kbn = 'map'
				AND pm.status_kbn = 'published'
		);

COMMENT ON VIEW photo.portfolio_photo_location IS '地図型のポートフォリオに表示する写真の撮影場所 : 位置情報を公開している、公開中の地図型ポートフォリオに設定された写真のみ（portfolio_reader 向け）';

GRANT SELECT ON photo.portfolio_photo_location TO portfolio_reader;
