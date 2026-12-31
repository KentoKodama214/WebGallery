-- 管理者用アクセス解析の集計（selectPortfolioRanking等）のテストデータ。集計期間は 2026-11-01 00:00 〜 2026-12-01 00:00（日本時間、終了は含まない）を想定する
-- common.account
insert into common.account values(1, 1, '2000-01-01 09:00:00 Asia/Tokyo', 1, '2001-01-01 09:00:00 Asia/Tokyo', false, 'aaaaaaaa', 'AAAAAAAA', '1991-02-14', 'none', 'none', 'none', '', '2002-01-01 09:00:00 Asia/Tokyo', 0, false);
insert into common.account values(2, 2, '2000-01-02 09:00:00 Asia/Tokyo', 2, '2001-01-02 09:00:00 Asia/Tokyo', false, 'bbbbbbbb', 'BBBBBBBB', '1900-01-01', 'none', 'none', 'none', '', '2002-01-01 09:00:00 Asia/Tokyo', 0, false);
insert into common.account values(3, 3, '2000-01-03 09:00:00 Asia/Tokyo', 3, '2001-01-03 09:00:00 Asia/Tokyo', false, 'cccccccc', 'CCCCCCCC', '1900-01-01', 'none', 'none', 'none', '', '2002-01-01 09:00:00 Asia/Tokyo', 0, false);

-- photo.portfolio_mst
-- account_no=1：ポートフォリオ1〜6、account_no=2：ポートフォリオ1（下書き。下書きに戻された後も過去の閲覧は集計する）
insert into photo.portfolio_mst values(1, 1, 1, 1, '2000-01-01 09:00:00 Asia/Tokyo', 1, '2001-01-01 09:00:00 Asia/Tokyo', 'ポートフォリオ11', '', 'feature', '{}', 1, 'published', 1);
insert into photo.portfolio_mst values(2, 1, 2, 1, '2000-01-01 09:00:00 Asia/Tokyo', 1, '2001-01-01 09:00:00 Asia/Tokyo', 'ポートフォリオ12', '', 'feature', '{}', 1, 'published', 2);
insert into photo.portfolio_mst values(3, 1, 3, 1, '2000-01-01 09:00:00 Asia/Tokyo', 1, '2001-01-01 09:00:00 Asia/Tokyo', 'ポートフォリオ13', '', 'feature', '{}', 1, 'published', 3);
insert into photo.portfolio_mst values(4, 1, 4, 1, '2000-01-01 09:00:00 Asia/Tokyo', 1, '2001-01-01 09:00:00 Asia/Tokyo', 'ポートフォリオ14', '', 'feature', '{}', 1, 'published', 4);
insert into photo.portfolio_mst values(5, 1, 5, 1, '2000-01-01 09:00:00 Asia/Tokyo', 1, '2001-01-01 09:00:00 Asia/Tokyo', 'ポートフォリオ15', '', 'feature', '{}', 1, 'published', 5);
insert into photo.portfolio_mst values(6, 1, 6, 1, '2000-01-01 09:00:00 Asia/Tokyo', 1, '2001-01-01 09:00:00 Asia/Tokyo', 'ポートフォリオ16', '', 'feature', '{}', 1, 'published', 6);
insert into photo.portfolio_mst values(7, 2, 1, 2, '2000-01-01 09:00:00 Asia/Tokyo', 2, '2001-01-01 09:00:00 Asia/Tokyo', 'ポートフォリオ21', '', 'feature', '{}', 1, 'draft', 1);
select setval('photo.portfolio_mst_id_seq', (select max(id) from photo.portfolio_mst));

-- photo.portfolio_view_log
-- 期間内：account_no=1 はポートフォリオ1×3・2×2・3×2・4〜6×各1（計10。ポートフォリオ4の1件は期間の開始日時ちょうど）、account_no=2 はポートフォリオ1×4
-- 国：account_no=1 は全てJP、account_no=2 はUS×3・未解決（空文字）×1
-- 期間外：account_no=2 のポートフォリオ1に、開始日時の直前と終了日時ちょうどの各1件。account_no=3 はポートフォリオも閲覧もなし
insert into photo.portfolio_view_log values(1, 1, 1, 0, '', '203.0.113.1', '203.0.113.1', 'JP', '', 1, '2026-11-15 12:00:00 Asia/Tokyo');
insert into photo.portfolio_view_log values(2, 1, 1, 0, '', '203.0.113.2', '203.0.113.2', 'JP', '', 1, '2026-11-15 12:00:00 Asia/Tokyo');
insert into photo.portfolio_view_log values(3, 1, 1, 0, '', '203.0.113.3', '203.0.113.3', 'JP', '', 1, '2026-11-15 12:00:00 Asia/Tokyo');
insert into photo.portfolio_view_log values(4, 1, 2, 0, '', '203.0.113.4', '203.0.113.4', 'JP', '', 1, '2026-11-15 12:00:00 Asia/Tokyo');
insert into photo.portfolio_view_log values(5, 1, 2, 0, '', '203.0.113.5', '203.0.113.5', 'JP', '', 1, '2026-11-15 12:00:00 Asia/Tokyo');
insert into photo.portfolio_view_log values(6, 1, 3, 0, '', '203.0.113.6', '203.0.113.6', 'JP', '', 1, '2026-11-15 12:00:00 Asia/Tokyo');
insert into photo.portfolio_view_log values(7, 1, 3, 0, '', '203.0.113.7', '203.0.113.7', 'JP', '', 1, '2026-11-15 12:00:00 Asia/Tokyo');
insert into photo.portfolio_view_log values(8, 1, 5, 0, '', '203.0.113.8', '203.0.113.8', 'JP', '', 1, '2026-11-15 12:00:00 Asia/Tokyo');
insert into photo.portfolio_view_log values(9, 1, 6, 0, '', '203.0.113.9', '203.0.113.9', 'JP', '', 1, '2026-11-15 12:00:00 Asia/Tokyo');
insert into photo.portfolio_view_log values(10, 1, 4, 0, '', '203.0.113.10', '203.0.113.10', 'JP', '', 1, '2026-11-01 00:00:00 Asia/Tokyo');
insert into photo.portfolio_view_log values(11, 2, 1, 0, '', '203.0.113.11', '203.0.113.11', 'US', '', 2, '2026-11-15 12:00:00 Asia/Tokyo');
insert into photo.portfolio_view_log values(12, 2, 1, 0, '', '203.0.113.12', '203.0.113.12', 'US', '', 2, '2026-11-15 12:00:00 Asia/Tokyo');
insert into photo.portfolio_view_log values(13, 2, 1, 0, '', '203.0.113.13', '203.0.113.13', 'US', '', 2, '2026-11-15 12:00:00 Asia/Tokyo');
insert into photo.portfolio_view_log values(14, 2, 1, 0, '', '203.0.113.14', '203.0.113.14', '', '', 2, '2026-11-15 12:00:00 Asia/Tokyo');
insert into photo.portfolio_view_log values(15, 2, 1, 0, '', '203.0.113.15', '203.0.113.15', 'JP', '', 2, '2026-10-31 23:59:59 Asia/Tokyo');
insert into photo.portfolio_view_log values(16, 2, 1, 0, '', '203.0.113.16', '203.0.113.16', 'JP', '', 2, '2026-12-01 00:00:00 Asia/Tokyo');
select setval('photo.portfolio_view_log_portfolio_view_log_no_seq', (select max(portfolio_view_log_no) from photo.portfolio_view_log));
