-- common.account
insert into common.account values(1, 1, '2000-01-01 09:00:00 Asia/Tokyo', 1, '2001-01-01 09:00:00 Asia/Tokyo', false, 'aaaaaaaa', 'AAAAAAAA', '1991-02-14', 'none', 'none', 'none', '', '2002-01-01 09:00:00 Asia/Tokyo', 0, false);
insert into common.account values(2, 2, '2000-01-02 09:00:00 Asia/Tokyo', 2, '2001-01-02 09:00:00 Asia/Tokyo', false, 'bbbbbbbb', 'BBBBBBBB', '1900-01-01', 'none', 'none', 'none', '', '2002-01-01 09:00:00 Asia/Tokyo', 0, false);

-- photo.portfolio_mst
-- account_no=1：公開中（番号1）、下書き（番号2）、公開中（番号3）
-- account_no=2：公開中（番号1）
insert into photo.portfolio_mst values(1, 1, 1, 1, '2000-01-01 09:00:00 Asia/Tokyo', 1, '2001-01-01 09:00:00 Asia/Tokyo', 'ポートフォリオ11', '', 'feature', '{}', 1, 'published', 1);
insert into photo.portfolio_mst values(2, 1, 2, 1, '2000-01-02 09:00:00 Asia/Tokyo', 1, '2001-02-01 09:00:00 Asia/Tokyo', 'ポートフォリオ12', '', 'feature', '{}', 1, 'draft', 2);
insert into photo.portfolio_mst values(3, 1, 3, 1, '2000-01-03 09:00:00 Asia/Tokyo', 1, '2001-03-01 09:00:00 Asia/Tokyo', 'ポートフォリオ13', '', 'feature', '{}', 1, 'published', 3);
insert into photo.portfolio_mst values(4, 2, 1, 2, '2000-01-04 09:00:00 Asia/Tokyo', 2, '2001-01-04 09:00:00 Asia/Tokyo', 'ポートフォリオ21', '', 'feature', '{}', 1, 'published', 1);
select setval('photo.portfolio_mst_id_seq', (select max(id) from photo.portfolio_mst));

-- photo.portfolio_view_log
-- account_no=1のポートフォリオ1：閲覧者2（ログイン中）・未ログインの2件、ポートフォリオ3：閲覧者2の1件
-- account_no=2のポートフォリオ1：閲覧者1の1件
insert into photo.portfolio_view_log values(1, 1, 1, 2, 'https://example.com/', '203.0.113.1', '203.0.113.1', 'JP', 'Tokyo', 1, '2000-01-01 09:00:00 Asia/Tokyo');
insert into photo.portfolio_view_log values(2, 1, 1, 0, '', '203.0.113.2', '203.0.113.2', '', '', 1, '2000-01-02 09:00:00 Asia/Tokyo');
insert into photo.portfolio_view_log values(3, 1, 3, 2, '', '203.0.113.3', '203.0.113.3', 'US', 'California', 1, '2000-01-03 09:00:00 Asia/Tokyo');
insert into photo.portfolio_view_log values(4, 2, 1, 1, '', '203.0.113.4', '203.0.113.4', 'JP', 'Osaka', 2, '2000-01-04 09:00:00 Asia/Tokyo');
select setval('photo.portfolio_view_log_portfolio_view_log_no_seq', (select max(portfolio_view_log_no) from photo.portfolio_view_log));
