package com.web.gallery.infrastructure.persistence.mapper.photo;

import static org.junit.jupiter.api.Assertions.*;

import com.web.gallery.domain.enumeration.DirectionEnum;
import com.web.gallery.domain.enumeration.SortPhotoEnum;
import com.web.gallery.infrastructure.persistence.entity.photo.PhotoListFilterLog;
import com.web.gallery.infrastructure.persistence.entity.photo.PhotoListFilterLogCondition;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;

@MybatisTest
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
public class PhotoListFilterLogMapperTest {
  @Autowired private PhotoListFilterLogMapper photoListFilterLogMapper;

  @Autowired private JdbcTemplate jdbcTemplate;

  private List<PhotoListFilterLog> getPhotoListFilterLogList(String condition) {
    return jdbcTemplate.query(
        "SELECT * FROM photo.photo_list_filter_log WHERE " + condition,
        (rs, rowNum) ->
            PhotoListFilterLog.builder()
                .photoListFilterLogNo(rs.getLong("photo_list_filter_log_no"))
                .photoAccountNo(rs.getLong("photo_account_no"))
                .accountNo(rs.getLong("account_no"))
                .directionKbn(DirectionEnum.getOrDefault(rs.getString("direction_kbn")))
                .isFavorite(rs.getBoolean("is_favorite"))
                .tagList(rs.getString("tag_list"))
                .sortBy(SortPhotoEnum.getOrDefault(rs.getString("sort_by")))
                .referer(rs.getString("referer"))
                .ipAddress(rs.getString("ip_address"))
                .ipNetwork(rs.getString("ip_network"))
                .country(rs.getString("country"))
                .region(rs.getString("region"))
                .createdBy(rs.getLong("created_by"))
                .createdAt(rs.getObject("created_at", OffsetDateTime.class))
                .build());
  }

  private void insertAccount() {
    jdbcTemplate.update(
        "INSERT INTO common.account VALUES"
            + " (1, 1, '2000-01-01 09:00:00 Asia/Tokyo', 1, '2001-01-01 09:00:00 Asia/Tokyo',"
            + " false, 'aaaaaaaa', 'AAAAAAAA', '1991-02-14', 'none', 'none',"
            + " 'none', '', '2002-01-01 09:00:00 Asia/Tokyo', 0, false)");
  }

  @Nested
  @Order(1)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  @Sql("/sql/common/cleanup.sql")
  class insert {
    @Test
    @Order(1)
    @DisplayName("正常系：全項目が設定されている場合、そのまま登録されること")
    void insert_withAllValues() {
      insertAccount();
      PhotoListFilterLog insertLog =
          PhotoListFilterLog.builder()
              .photoAccountNo(1L)
              .accountNo(1L)
              .directionKbn(DirectionEnum.VERTICAL)
              .isFavorite(true)
              .tagList("風景")
              .sortBy(SortPhotoEnum.FAVORITE)
              .referer("https://example.com/")
              .ipAddress("203.0.113.9")
              .ipNetwork("203.0.113.9")
              .country("JP")
              .region("Tokyo")
              .createdBy(1L)
              .build();

      OffsetDateTime transactionNow =
          jdbcTemplate.queryForObject("SELECT NOW()", OffsetDateTime.class);
      Integer actualCount = photoListFilterLogMapper.insert(insertLog, 30, 20);
      assertEquals(1, actualCount);

      List<PhotoListFilterLog> actualData = getPhotoListFilterLogList("photo_account_no=1");
      assertEquals(1, actualData.size());
      assertEquals(1L, actualData.getFirst().getAccountNo());
      assertEquals(DirectionEnum.VERTICAL, actualData.getFirst().getDirectionKbn());
      assertTrue(actualData.getFirst().getIsFavorite());
      assertEquals("風景", actualData.getFirst().getTagList());
      assertEquals(SortPhotoEnum.FAVORITE, actualData.getFirst().getSortBy());
      assertEquals("https://example.com/", actualData.getFirst().getReferer());
      assertEquals("203.0.113.9", actualData.getFirst().getIpAddress());
      assertEquals("JP", actualData.getFirst().getCountry());
      assertEquals("Tokyo", actualData.getFirst().getRegion());
      assertEquals(1L, actualData.getFirst().getCreatedBy());
      assertEquals(transactionNow, actualData.getFirst().getCreatedAt());
    }

    @Test
    @Order(2)
    @DisplayName("異常系：任意項目（tagList・referer・country・region）が未設定の場合、空文字で登録されること")
    void insert_withoutOptionalValues() {
      insertAccount();
      PhotoListFilterLog insertLog =
          PhotoListFilterLog.builder()
              .photoAccountNo(1L)
              .accountNo(0L)
              .directionKbn(DirectionEnum.NONE)
              .isFavorite(false)
              .tagList(null)
              .sortBy(SortPhotoEnum.PHOTO_AT)
              .referer(null)
              .ipAddress("203.0.113.9")
              .ipNetwork("203.0.113.9")
              .country(null)
              .region(null)
              .createdBy(1L)
              .build();

      Integer actualCount = photoListFilterLogMapper.insert(insertLog, 30, 20);
      assertEquals(1, actualCount);

      List<PhotoListFilterLog> actualData = getPhotoListFilterLogList("photo_account_no=1");
      assertEquals(1, actualData.size());
      assertEquals("", actualData.getFirst().getTagList());
      assertEquals("", actualData.getFirst().getReferer());
      assertEquals("", actualData.getFirst().getCountry());
      assertEquals("", actualData.getFirst().getRegion());
    }

    @Test
    @Order(3)
    @DisplayName("正常系：同じギャラリー・送信元IP・閲覧者・絞り込み条件の記録が時間幅内にある場合は登録せず、条件が異なれば登録すること")
    void insert_dedup() {
      insertAccount();
      PhotoListFilterLog.PhotoListFilterLogBuilder base =
          PhotoListFilterLog.builder()
              .photoAccountNo(1L)
              .accountNo(0L)
              .directionKbn(DirectionEnum.VERTICAL)
              .isFavorite(false)
              .tagList("風景")
              .sortBy(SortPhotoEnum.FAVORITE)
              .ipAddress("203.0.113.9")
              .ipNetwork("203.0.113.9")
              .createdBy(1L);

      assertEquals(1, photoListFilterLogMapper.insert(base.build(), 30, 20));
      assertEquals(0, photoListFilterLogMapper.insert(base.build(), 30, 20));
      assertEquals(1, photoListFilterLogMapper.insert(base.tagList("夜景").build(), 30, 20));

      jdbcTemplate.update(
          "UPDATE photo.photo_list_filter_log SET created_at = NOW() - interval '31 minutes'");
      assertEquals(1, photoListFilterLogMapper.insert(base.tagList("風景").build(), 30, 20));
      assertEquals(3, getPhotoListFilterLogList("photo_account_no=1").size());
    }

    @Test
    @Order(4)
    @DisplayName("正常系：絞り込み条件が異なっても、同じギャラリー・送信元ネットワーク・閲覧者の記録が時間幅内に上限件数に達していれば登録しないこと")
    void insert_maxRecordsPerWindow() {
      insertAccount();
      PhotoListFilterLog.PhotoListFilterLogBuilder base =
          PhotoListFilterLog.builder()
              .photoAccountNo(1L)
              .accountNo(0L)
              .directionKbn(DirectionEnum.VERTICAL)
              .isFavorite(false)
              .sortBy(SortPhotoEnum.FAVORITE)
              .ipAddress("2001:db8:1:2::1")
              .ipNetwork("2001:db8:1:2::/64")
              .createdBy(1L);

      assertEquals(1, photoListFilterLogMapper.insert(base.tagList("a").build(), 30, 2));
      assertEquals(1, photoListFilterLogMapper.insert(base.tagList("b").build(), 30, 2));
      // タグを変えても、上限件数（2件）に達しているため登録しない
      assertEquals(0, photoListFilterLogMapper.insert(base.tagList("c").build(), 30, 2));
      // 同じ/64内の別アドレスも同じ送信元として数える
      assertEquals(
          0,
          photoListFilterLogMapper.insert(
              base.tagList("d").ipAddress("2001:db8:1:2::2").build(), 30, 2));
      // 送信元ネットワーク・閲覧者が異なれば別枠
      assertEquals(
          1,
          photoListFilterLogMapper.insert(
              base.tagList("e").ipAddress("2001:db8:1:3::1").ipNetwork("2001:db8:1:3::/64").build(),
              30,
              2));
      assertEquals(
          1,
          photoListFilterLogMapper.insert(
              base.tagList("f")
                  .ipAddress("2001:db8:1:2::1")
                  .ipNetwork("2001:db8:1:2::/64")
                  .accountNo(1L)
                  .build(),
              30,
              2));

      // 時間幅より前の記録は数えない
      jdbcTemplate.update(
          "UPDATE photo.photo_list_filter_log SET created_at = NOW() - interval '31 minutes'");
      assertEquals(
          1, photoListFilterLogMapper.insert(base.tagList("g").accountNo(0L).build(), 30, 2));
      assertEquals(5, getPhotoListFilterLogList("photo_account_no=1").size());
    }
  }

  @Nested
  @Order(2)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  @Sql("/sql/common/cleanup.sql")
  @Sql("/sql/mapper/PhotoListFilterLogMapperTest.sql")
  class delete {
    @Test
    @Order(1)
    @DisplayName("正常系：写真アカウント番号でのdelete")
    void delete_by_photoAccountNo() {
      PhotoListFilterLogCondition deleteCondition =
          PhotoListFilterLogCondition.byPhotoAccountNo(1L);
      Integer actual = photoListFilterLogMapper.delete(deleteCondition);
      assertEquals(2, actual);

      List<PhotoListFilterLog> actualData = getPhotoListFilterLogList("photo_account_no=1");
      assertEquals(0, actualData.size());

      List<PhotoListFilterLog> actualRestData = getPhotoListFilterLogList("photo_account_no<>1");
      assertEquals(1, actualRestData.size());
    }
  }

  @Nested
  @Order(3)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  @Sql("/sql/common/cleanup.sql")
  class deleteExpired {
    @Test
    @Order(1)
    @DisplayName("正常系：保持日数を過ぎたログだけを削除し、削除件数を返すこと")
    void deleteExpired_success() {
      insertAccount();
      PhotoListFilterLog.PhotoListFilterLogBuilder base =
          PhotoListFilterLog.builder()
              .photoAccountNo(1L)
              .accountNo(0L)
              .directionKbn(DirectionEnum.VERTICAL)
              .isFavorite(false)
              .sortBy(SortPhotoEnum.FAVORITE)
              .createdBy(1L);
      photoListFilterLogMapper.insert(
          base.ipAddress("203.0.113.9").ipNetwork("203.0.113.9").build(), 30, 20);
      photoListFilterLogMapper.insert(
          base.ipAddress("203.0.113.10").ipNetwork("203.0.113.10").build(), 30, 20);
      jdbcTemplate.update(
          "UPDATE photo.photo_list_filter_log SET created_at = NOW() - interval '400 days'"
              + " WHERE ip_address = '203.0.113.9'");

      assertEquals(1, photoListFilterLogMapper.deleteExpired(395));

      List<PhotoListFilterLog> actual = getPhotoListFilterLogList("photo_account_no=1");
      assertEquals(1, actual.size());
      assertEquals("203.0.113.10", actual.getFirst().getIpAddress());
    }
  }

  @Nested
  @Order(4)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class lockForDedup {
    @Test
    @Order(1)
    @DisplayName("正常系：アドバイザリロックを取得し1を返すこと")
    void lockForDedup_success() {
      assertEquals(
          1, photoListFilterLogMapper.lockForDedup("photo_list_filter_log:1:203.0.113.9:0"));
    }
  }
}
