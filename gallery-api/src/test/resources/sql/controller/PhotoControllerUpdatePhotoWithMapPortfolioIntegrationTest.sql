-- PhotoControllerIntegrationTest.sql に重ねて投入し、更新対象の写真（account_no=1の写真番号1。ロケーション1・位置情報公開）を使用するポートフォリオを用意する
-- 写真4は撮影場所をロケーション2（位置情報公開）にし、地図に表示できる写真として使う
update photo.photo_mst set location_no = 2 where account_no = 1 and photo_no = 4;

-- photo.portfolio_mst
-- 番号1：地図型・公開中（写真1・写真2（撮影場所なし））→ 写真1が地図に表示できなくなると、地図に表示できる写真がなくなり下書きに戻る
-- 番号2：地図型・公開中（写真1・写真4）→ 写真4が地図に表示できるため、公開のまま
-- 番号3：フィーチャー型・公開中（写真1）→ 地図型ではないため、公開のまま
-- 番号4：地図型・下書き（写真1）→ 下書きのまま（下書きに戻したものとして返さない）
insert into photo.portfolio_mst values(DEFAULT, 1, 1, 1, '2000-01-01 09:00:00 Asia/Tokyo', 1, '2001-01-01 09:00:00 Asia/Tokyo', '撮影地めぐり', '', 'map', '{}', 1, 'published', 1);
insert into photo.portfolio_mst values(DEFAULT, 1, 2, 1, '2000-01-02 09:00:00 Asia/Tokyo', 1, '2001-02-01 09:00:00 Asia/Tokyo', '旅の地図', '', 'map', '{}', 1, 'published', 2);
insert into photo.portfolio_mst values(DEFAULT, 1, 3, 1, '2000-01-03 09:00:00 Asia/Tokyo', 1, '2001-03-01 09:00:00 Asia/Tokyo', '日本の自然', '', 'feature', '{}', 1, 'published', 3);
insert into photo.portfolio_mst values(DEFAULT, 1, 4, 1, '2000-01-04 09:00:00 Asia/Tokyo', 1, '2001-04-01 09:00:00 Asia/Tokyo', '下書きの地図', '', 'map', '{}', 1, 'draft', 4);

-- photo.portfolio_photo
insert into photo.portfolio_photo values(DEFAULT, 1, 1, 1, 1, '2000-01-01 09:00:00 Asia/Tokyo', 1, '{}');
insert into photo.portfolio_photo values(DEFAULT, 1, 1, 2, 1, '2000-01-01 09:00:00 Asia/Tokyo', 2, '{}');
insert into photo.portfolio_photo values(DEFAULT, 1, 2, 1, 1, '2000-01-02 09:00:00 Asia/Tokyo', 1, '{}');
insert into photo.portfolio_photo values(DEFAULT, 1, 2, 4, 1, '2000-01-02 09:00:00 Asia/Tokyo', 2, '{}');
insert into photo.portfolio_photo values(DEFAULT, 1, 3, 1, 1, '2000-01-03 09:00:00 Asia/Tokyo', 1, '{"theme": "テーマ1"}');
insert into photo.portfolio_photo values(DEFAULT, 1, 4, 1, 1, '2000-01-04 09:00:00 Asia/Tokyo', 1, '{}');
