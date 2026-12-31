-- 管理者用アクセス解析の集計（selectPhotoRanking等）のテストデータ。集計期間は 2026-11-01 00:00 〜 2026-12-01 00:00（日本時間、終了は含まない）を想定する
-- common.account
insert into common.account values(1, 1, '2000-01-01 09:00:00 Asia/Tokyo', 1, '2001-01-01 09:00:00 Asia/Tokyo', false, 'aaaaaaaa', 'AAAAAAAA', '1991-02-14', 'none', 'none', 'none', '', '2002-01-01 09:00:00 Asia/Tokyo', 0, false);
insert into common.account values(2, 2, '2000-01-02 09:00:00 Asia/Tokyo', 2, '2001-01-02 09:00:00 Asia/Tokyo', false, 'bbbbbbbb', 'BBBBBBBB', '1900-01-01', 'none', 'none', 'none', '', '2002-01-01 09:00:00 Asia/Tokyo', 0, false);
insert into common.account values(3, 3, '2000-01-03 09:00:00 Asia/Tokyo', 3, '2001-01-03 09:00:00 Asia/Tokyo', false, 'cccccccc', 'CCCCCCCC', '1900-01-01', 'none', 'none', 'none', '', '2002-01-01 09:00:00 Asia/Tokyo', 0, false);

-- photo.photo_mst
-- account_no=1：写真1〜7、account_no=2：写真1〜2、account_no=3：写真1（削除済み）
insert into photo.photo_mst values(DEFAULT, 1, 1, 1, '2000-01-01 09:00:00 Asia/Tokyo', 1, '2000-01-01 09:00:00 Asia/Tokyo', false, '2021-01-01 09:00:00 Asia/Tokyo', 1, 'https://www.xxx.com/DSC11.jpg', 'DSC11.jpg', 'タイトル11', 'title11', '', 'vertical', 24, 8.0, 1, 100, true);
insert into photo.photo_mst values(DEFAULT, 1, 2, 1, '2000-01-01 09:00:00 Asia/Tokyo', 1, '2000-01-01 09:00:00 Asia/Tokyo', false, '2021-01-01 09:00:00 Asia/Tokyo', 1, 'https://www.xxx.com/DSC12.jpg', 'DSC12.jpg', 'タイトル12', 'title12', '', 'vertical', 24, 8.0, 1, 100, true);
insert into photo.photo_mst values(DEFAULT, 1, 3, 1, '2000-01-01 09:00:00 Asia/Tokyo', 1, '2000-01-01 09:00:00 Asia/Tokyo', false, '2021-01-01 09:00:00 Asia/Tokyo', 1, 'https://www.xxx.com/DSC13.jpg', 'DSC13.jpg', 'タイトル13', 'title13', '', 'vertical', 24, 8.0, 1, 100, true);
insert into photo.photo_mst values(DEFAULT, 1, 4, 1, '2000-01-01 09:00:00 Asia/Tokyo', 1, '2000-01-01 09:00:00 Asia/Tokyo', false, '2021-01-01 09:00:00 Asia/Tokyo', 1, 'https://www.xxx.com/DSC14.jpg', 'DSC14.jpg', 'タイトル14', 'title14', '', 'vertical', 24, 8.0, 1, 100, true);
insert into photo.photo_mst values(DEFAULT, 1, 5, 1, '2000-01-01 09:00:00 Asia/Tokyo', 1, '2000-01-01 09:00:00 Asia/Tokyo', false, '2021-01-01 09:00:00 Asia/Tokyo', 1, 'https://www.xxx.com/DSC15.jpg', 'DSC15.jpg', 'タイトル15', 'title15', '', 'vertical', 24, 8.0, 1, 100, true);
insert into photo.photo_mst values(DEFAULT, 1, 6, 1, '2000-01-01 09:00:00 Asia/Tokyo', 1, '2000-01-01 09:00:00 Asia/Tokyo', false, '2021-01-01 09:00:00 Asia/Tokyo', 1, 'https://www.xxx.com/DSC16.jpg', 'DSC16.jpg', 'タイトル16', 'title16', '', 'vertical', 24, 8.0, 1, 100, true);
insert into photo.photo_mst values(DEFAULT, 1, 7, 1, '2000-01-01 09:00:00 Asia/Tokyo', 1, '2000-01-01 09:00:00 Asia/Tokyo', false, '2021-01-01 09:00:00 Asia/Tokyo', 1, 'https://www.xxx.com/DSC17.jpg', 'DSC17.jpg', 'タイトル17', 'title17', '', 'vertical', 24, 8.0, 1, 100, true);
insert into photo.photo_mst values(DEFAULT, 2, 1, 2, '2000-01-01 09:00:00 Asia/Tokyo', 2, '2000-01-01 09:00:00 Asia/Tokyo', false, '2021-01-01 09:00:00 Asia/Tokyo', 1, 'https://www.xxx.com/DSC21.jpg', 'DSC21.jpg', 'タイトル21', 'title21', '', 'vertical', 24, 8.0, 1, 100, true);
insert into photo.photo_mst values(DEFAULT, 2, 2, 2, '2000-01-01 09:00:00 Asia/Tokyo', 2, '2000-01-01 09:00:00 Asia/Tokyo', false, '2021-01-01 09:00:00 Asia/Tokyo', 1, 'https://www.xxx.com/DSC22.jpg', 'DSC22.jpg', 'タイトル22', 'title22', '', 'vertical', 24, 8.0, 1, 100, true);
insert into photo.photo_mst values(DEFAULT, 3, 1, 3, '2000-01-01 09:00:00 Asia/Tokyo', 3, '2000-01-01 09:00:00 Asia/Tokyo', true, '2021-01-01 09:00:00 Asia/Tokyo', 1, 'https://www.xxx.com/DSC31.jpg', 'DSC31.jpg', 'タイトル31', 'title31', '', 'vertical', 24, 8.0, 1, 100, true);

-- photo.photo_view_log
-- 期間内：account_no=1 は写真1×3・写真2×2・写真3×2・写真4〜7×各1（計11。写真4の1件は期間の開始日時ちょうど）
--         account_no=2 は写真1×4・写真2×1（計5）、account_no=3 は写真1×5（計5。削除済みの写真）
-- 国：account_no=1 は全てJP、account_no=2 の写真1はUS・写真2は未解決（空文字）、account_no=3 はJP×4・GB×1
-- 期間外：account_no=2 の写真2に、開始日時の直前と終了日時ちょうどの各1件
insert into photo.photo_view_log values(1, 1, 1, 0, '', '203.0.113.1', '203.0.113.1', 'JP', '', 1, '2026-11-15 12:00:00 Asia/Tokyo');
insert into photo.photo_view_log values(2, 1, 1, 0, '', '203.0.113.2', '203.0.113.2', 'JP', '', 1, '2026-11-15 12:00:00 Asia/Tokyo');
insert into photo.photo_view_log values(3, 1, 1, 0, '', '203.0.113.3', '203.0.113.3', 'JP', '', 1, '2026-11-15 12:00:00 Asia/Tokyo');
insert into photo.photo_view_log values(4, 1, 2, 0, '', '203.0.113.4', '203.0.113.4', 'JP', '', 1, '2026-11-15 12:00:00 Asia/Tokyo');
insert into photo.photo_view_log values(5, 1, 2, 0, '', '203.0.113.5', '203.0.113.5', 'JP', '', 1, '2026-11-15 12:00:00 Asia/Tokyo');
insert into photo.photo_view_log values(6, 1, 3, 0, '', '203.0.113.6', '203.0.113.6', 'JP', '', 1, '2026-11-15 12:00:00 Asia/Tokyo');
insert into photo.photo_view_log values(7, 1, 3, 0, '', '203.0.113.7', '203.0.113.7', 'JP', '', 1, '2026-11-15 12:00:00 Asia/Tokyo');
insert into photo.photo_view_log values(8, 1, 5, 0, '', '203.0.113.8', '203.0.113.8', 'JP', '', 1, '2026-11-15 12:00:00 Asia/Tokyo');
insert into photo.photo_view_log values(9, 1, 6, 0, '', '203.0.113.9', '203.0.113.9', 'JP', '', 1, '2026-11-15 12:00:00 Asia/Tokyo');
insert into photo.photo_view_log values(10, 1, 7, 0, '', '203.0.113.10', '203.0.113.10', 'JP', '', 1, '2026-11-15 12:00:00 Asia/Tokyo');
insert into photo.photo_view_log values(11, 1, 4, 0, '', '203.0.113.11', '203.0.113.11', 'JP', '', 1, '2026-11-01 00:00:00 Asia/Tokyo');
insert into photo.photo_view_log values(12, 2, 1, 0, '', '203.0.113.12', '203.0.113.12', 'US', '', 2, '2026-11-15 12:00:00 Asia/Tokyo');
insert into photo.photo_view_log values(13, 2, 1, 0, '', '203.0.113.13', '203.0.113.13', 'US', '', 2, '2026-11-15 12:00:00 Asia/Tokyo');
insert into photo.photo_view_log values(14, 2, 1, 0, '', '203.0.113.14', '203.0.113.14', 'US', '', 2, '2026-11-15 12:00:00 Asia/Tokyo');
insert into photo.photo_view_log values(15, 2, 1, 0, '', '203.0.113.15', '203.0.113.15', 'US', '', 2, '2026-11-15 12:00:00 Asia/Tokyo');
insert into photo.photo_view_log values(16, 2, 2, 0, '', '203.0.113.16', '203.0.113.16', '', '', 2, '2026-11-15 12:00:00 Asia/Tokyo');
insert into photo.photo_view_log values(17, 3, 1, 0, '', '203.0.113.17', '203.0.113.17', 'JP', '', 3, '2026-11-15 12:00:00 Asia/Tokyo');
insert into photo.photo_view_log values(18, 3, 1, 0, '', '203.0.113.18', '203.0.113.18', 'JP', '', 3, '2026-11-15 12:00:00 Asia/Tokyo');
insert into photo.photo_view_log values(19, 3, 1, 0, '', '203.0.113.19', '203.0.113.19', 'JP', '', 3, '2026-11-15 12:00:00 Asia/Tokyo');
insert into photo.photo_view_log values(20, 3, 1, 0, '', '203.0.113.20', '203.0.113.20', 'JP', '', 3, '2026-11-15 12:00:00 Asia/Tokyo');
insert into photo.photo_view_log values(21, 3, 1, 0, '', '203.0.113.21', '203.0.113.21', 'GB', '', 3, '2026-11-15 12:00:00 Asia/Tokyo');
insert into photo.photo_view_log values(22, 2, 2, 0, '', '203.0.113.22', '203.0.113.22', 'JP', '', 2, '2026-10-31 23:59:59 Asia/Tokyo');
insert into photo.photo_view_log values(23, 2, 2, 0, '', '203.0.113.23', '203.0.113.23', 'JP', '', 2, '2026-12-01 00:00:00 Asia/Tokyo');
select setval('photo.photo_view_log_photo_view_log_no_seq', (select max(photo_view_log_no) from photo.photo_view_log));
