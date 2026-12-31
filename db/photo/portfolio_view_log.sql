/* Drop Tables */
DROP TABLE IF EXISTS photo.portfolio_view_log;


/* Create Tables */
CREATE TABLE photo.portfolio_view_log
(
	-- ポートフォリオ閲覧ログNo
	portfolio_view_log_no bigserial NOT NULL,
	-- ポートフォリオアカウント番号（閲覧対象ポートフォリオの所有者）
	portfolio_account_no bigint NOT NULL,
	-- ポートフォリオ番号
	portfolio_no bigint NOT NULL,
	-- 閲覧者のアカウント番号（ログイン中の場合のみ設定。未ログインの場合は0。センチネル値のため外部キー制約なし）
	account_no bigint NOT NULL,
	-- リファラ（遷移元のオリジン。パス・クエリ文字列は保存しない。取得できない場合は空文字）
	referer varchar(2048) NOT NULL DEFAULT '',
	-- 送信元IPアドレス
	ip_address varchar(45) NOT NULL,
	-- 送信元ネットワーク（IPv4はアドレスそのもの、IPv6は/64のプレフィックス。重複排除で同じ送信元とみなす単位。匿名化後は空文字）
	ip_network varchar(45) NOT NULL,
	-- 国（ISO 3166-1 alpha-2コード、未解決時は空文字）
	country varchar(2) NOT NULL DEFAULT '',
	-- 地域（都道府県等のサブディビジョン名、未解決時は空文字）
	region varchar(100) NOT NULL DEFAULT '',
	-- 作成者（portfolio_account_noと同一）
	created_by bigint NOT NULL,
	-- 作成日時
	created_at timestamptz NOT NULL DEFAULT NOW(),
	PRIMARY KEY (portfolio_view_log_no)
);


/* Create Foreign Keys */
-- ポートフォリオは物理削除され、ポートフォリオ番号は再利用されうる（MAX + 1 で採番）ため、
-- ポートフォリオの削除時にログも削除する。削除漏れを外部キー違反として検出できるよう外部キーを張る
ALTER TABLE photo.portfolio_view_log
	ADD FOREIGN KEY (portfolio_account_no, portfolio_no)
	REFERENCES photo.portfolio_mst (account_no, portfolio_no)
	ON UPDATE RESTRICT
	ON DELETE RESTRICT
;


/* Create Indexes */
-- ポートフォリオ単位の閲覧回数集計で使用する
CREATE INDEX idx_portfolio_view_log_portfolio ON photo.portfolio_view_log (portfolio_account_no, portfolio_no);
-- 管理者用アクセス解析で、閲覧日時の期間による絞り込みに使用する
CREATE INDEX idx_portfolio_view_log_created_at ON photo.portfolio_view_log (created_at);


/* Comments */
COMMENT ON TABLE photo.portfolio_view_log IS 'ポートフォリオ閲覧ログ（公開ページの詳細表示のみ記録。所有者本人の閲覧は記録しない）';
COMMENT ON COLUMN photo.portfolio_view_log.portfolio_view_log_no IS 'ポートフォリオ閲覧ログNo';
COMMENT ON COLUMN photo.portfolio_view_log.portfolio_account_no IS 'ポートフォリオアカウント番号（閲覧対象ポートフォリオの所有者）';
COMMENT ON COLUMN photo.portfolio_view_log.portfolio_no IS 'ポートフォリオ番号';
COMMENT ON COLUMN photo.portfolio_view_log.account_no IS '閲覧者のアカウント番号（ログイン中の場合のみ設定。未ログインの場合は0。センチネル値のため外部キー制約なし）';
COMMENT ON COLUMN photo.portfolio_view_log.referer IS 'リファラ（遷移元のオリジン。パス・クエリ文字列は保存しない。取得できない場合は空文字）';
COMMENT ON COLUMN photo.portfolio_view_log.ip_address IS '送信元IPアドレス';
COMMENT ON COLUMN photo.portfolio_view_log.ip_network IS '送信元ネットワーク: IPv4はアドレスそのもの、IPv6は/64のプレフィックス（例: 2001:db8:1:2::/64）。重複排除で同じ送信元とみなす単位。匿名化後は空文字';
COMMENT ON COLUMN photo.portfolio_view_log.country IS '国: ISO 3166-1 alpha-2コード。未解決時は空文字';
COMMENT ON COLUMN photo.portfolio_view_log.region IS '地域: 都道府県等のサブディビジョン名。未解決時は空文字';
COMMENT ON COLUMN photo.portfolio_view_log.created_by IS '作成者（portfolio_account_noと同一）';
COMMENT ON COLUMN photo.portfolio_view_log.created_at IS '作成日時';
