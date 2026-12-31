-- common.account
insert into common.account values(1, 1, '2000-01-01 09:00:00 Asia/Tokyo', 1, '2001-01-01 09:00:00 Asia/Tokyo', false, 'aaaaaaaa', 'AAAAAAAA', '1991-02-14', 'none', 'none', 'none', '', '2002-01-01 09:00:00 Asia/Tokyo', 0, false);
insert into common.account values(2, 2, '2000-01-02 09:00:00 Asia/Tokyo', 2, '2001-01-02 09:00:00 Asia/Tokyo', false, 'bbbbbbbb', 'BBBBBBBB', '1900-01-01', 'man', 'none', 'none', '', '2002-01-01 09:00:00 Asia/Tokyo', 0, false);
ALTER SEQUENCE common.account_account_no_seq RESTART 3;

-- photo.photo_mst
insert into photo.photo_mst values(DEFAULT, 1, 1, 1, '2000-01-01 09:00:00 Asia/Tokyo', 1, '2000-01-01 09:00:00 Asia/Tokyo', false, '2021-01-01 09:00:00 Asia/Tokyo', 1, 'https://www.xxx.com/DSC11.jpg', 'DSC11.jpg', 'タイトル11', 'title11', '', 'vertical', 24, 8.0, 1, 100, true);
insert into photo.photo_mst values(DEFAULT, 1, 2, 1, '2000-01-01 09:00:00 Asia/Tokyo', 1, '2000-01-01 09:00:00 Asia/Tokyo', false, '2021-01-01 09:00:00 Asia/Tokyo', 1, 'https://www.xxx.com/DSC12.jpg', 'DSC12.jpg', 'タイトル12', 'title12', '', 'vertical', 24, 8.0, 1, 100, true);
insert into photo.photo_mst values(DEFAULT, 2, 1, 2, '2000-01-01 09:00:00 Asia/Tokyo', 2, '2000-01-01 09:00:00 Asia/Tokyo', false, '2021-01-01 09:00:00 Asia/Tokyo', 1, 'https://www.xxx.com/DSC21.jpg', 'DSC21.jpg', 'タイトル21', 'title21', '', 'vertical', 24, 8.0, 1, 100, true);

-- photo.portfolio_mst
insert into photo.portfolio_mst values(1, 2, 1, 2, '2000-01-01 09:00:00 Asia/Tokyo', 2, '2001-01-01 09:00:00 Asia/Tokyo', 'ポートフォリオ21', '', 'feature', '{}', 1, 'published', 1);
select setval('photo.portfolio_mst_id_seq', (select max(id) from photo.portfolio_mst));

-- photo.photo_view_log
-- 2026年11月（日本時間）：account_no=1 の写真1×2（JP）・写真2×1（US）、account_no=2 の写真1×1（国は未解決）
-- 期間外：account_no=2 の写真1に、2026-12-01 00:00（日本時間）ちょうどの1件
insert into photo.photo_view_log values(1, 1, 1, 0, '', '203.0.113.1', '203.0.113.1', 'JP', '', 1, '2026-11-01 00:00:00 Asia/Tokyo');
insert into photo.photo_view_log values(2, 1, 1, 2, '', '203.0.113.2', '203.0.113.2', 'JP', '', 1, '2026-11-15 12:00:00 Asia/Tokyo');
insert into photo.photo_view_log values(3, 1, 2, 0, '', '203.0.113.3', '203.0.113.3', 'US', '', 1, '2026-11-15 12:00:00 Asia/Tokyo');
insert into photo.photo_view_log values(4, 2, 1, 0, '', '203.0.113.4', '203.0.113.4', '', '', 2, '2026-11-30 23:59:59 Asia/Tokyo');
insert into photo.photo_view_log values(5, 2, 1, 0, '', '203.0.113.5', '203.0.113.5', 'JP', '', 2, '2026-12-01 00:00:00 Asia/Tokyo');
select setval('photo.photo_view_log_photo_view_log_no_seq', (select max(photo_view_log_no) from photo.photo_view_log));

-- photo.portfolio_view_log
-- 2026年11月（日本時間）：account_no=2 のポートフォリオ1×2（JP）
insert into photo.portfolio_view_log values(1, 2, 1, 0, '', '203.0.113.1', '203.0.113.1', 'JP', '', 2, '2026-11-10 12:00:00 Asia/Tokyo');
insert into photo.portfolio_view_log values(2, 2, 1, 1, '', '203.0.113.2', '203.0.113.2', 'JP', '', 2, '2026-11-20 12:00:00 Asia/Tokyo');
select setval('photo.portfolio_view_log_portfolio_view_log_no_seq', (select max(portfolio_view_log_no) from photo.portfolio_view_log));
