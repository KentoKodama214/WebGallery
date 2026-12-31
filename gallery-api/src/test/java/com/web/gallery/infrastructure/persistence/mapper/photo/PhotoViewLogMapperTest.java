package com.web.gallery.infrastructure.persistence.mapper.photo;

import static org.junit.jupiter.api.Assertions.*;

import com.web.gallery.domain.constant.Consts;
import com.web.gallery.domain.model.common.IpAddress;
import com.web.gallery.infrastructure.persistence.dto.photo.AccountViewCountDto;
import com.web.gallery.infrastructure.persistence.dto.photo.CountryViewCountDto;
import com.web.gallery.infrastructure.persistence.dto.photo.PhotoViewCountDto;
import com.web.gallery.infrastructure.persistence.dto.photo.ViewStatisticsGetDto;
import com.web.gallery.infrastructure.persistence.entity.photo.PhotoViewLog;
import com.web.gallery.infrastructure.persistence.entity.photo.PhotoViewLogCondition;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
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
public class PhotoViewLogMapperTest {
  @Autowired private PhotoViewLogMapper photoViewLogMapper;

  @Autowired private JdbcTemplate jdbcTemplate;

  private List<PhotoViewLog> getPhotoViewLogList(String condition) {
    return jdbcTemplate.query(
        "SELECT * FROM photo.photo_view_log WHERE " + condition,
        (rs, rowNum) ->
            PhotoViewLog.builder()
                .photoViewLogNo(rs.getLong("photo_view_log_no"))
                .photoAccountNo(rs.getLong("photo_account_no"))
                .photoNo(rs.getLong("photo_no"))
                .accountNo(rs.getLong("account_no"))
                .referer(rs.getString("referer"))
                .ipAddress(rs.getString("ip_address"))
                .ipNetwork(rs.getString("ip_network"))
                .country(rs.getString("country"))
                .region(rs.getString("region"))
                .createdBy(rs.getLong("created_by"))
                .createdAt(rs.getObject("created_at", OffsetDateTime.class))
                .build());
  }

  private PhotoViewLog dedupLog(String ipAddress, Long accountNo) {
    return PhotoViewLog.builder()
        .photoAccountNo(1L)
        .photoNo(1L)
        .accountNo(accountNo)
        .referer("https://example.com")
        .ipAddress(ipAddress)
        .ipNetwork(new IpAddress(ipAddress).toNetwork().value())
        .createdBy(1L)
        .build();
  }

  private void insertAccountAndPhoto() {
    jdbcTemplate.update(
        "INSERT INTO common.account VALUES"
            + " (1, 1, '2000-01-01 09:00:00 Asia/Tokyo', 1, '2001-01-01 09:00:00 Asia/Tokyo',"
            + " false, 'aaaaaaaa', 'AAAAAAAA', '1991-02-14', 'none', 'none',"
            + " 'none', '', '2002-01-01 09:00:00 Asia/Tokyo', 0, false)");
    jdbcTemplate.update(
        "INSERT INTO photo.photo_mst VALUES"
            + " (DEFAULT, 1, 1, 1, '2000-01-01 09:00:00 Asia/Tokyo', 1,"
            + " '2000-01-01 09:00:00 Asia/Tokyo', false, '2021-01-01 09:00:00 Asia/Tokyo', 1,"
            + " 'https://www.xxx.com/DSC111.jpg', 'DSC111.jpg', 'タイトル11', 'title11',"
            + " 'キャプション11', 'vertical', 24, 8.0, 1, 100, true)");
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
      insertAccountAndPhoto();
      PhotoViewLog insertLog =
          PhotoViewLog.builder()
              .photoAccountNo(1L)
              .photoNo(1L)
              .accountNo(1L)
              .referer("https://example.com/")
              .ipAddress("203.0.113.9")
              .ipNetwork("203.0.113.9")
              .country("JP")
              .region("Tokyo")
              .createdBy(1L)
              .build();

      OffsetDateTime transactionNow =
          jdbcTemplate.queryForObject("SELECT NOW()", OffsetDateTime.class);
      Integer actualCount = photoViewLogMapper.insert(insertLog, 30);
      assertEquals(1, actualCount);

      List<PhotoViewLog> actualData = getPhotoViewLogList("photo_account_no=1");
      assertEquals(1, actualData.size());
      assertEquals(1L, actualData.getFirst().getPhotoNo());
      assertEquals(1L, actualData.getFirst().getAccountNo());
      assertEquals("https://example.com/", actualData.getFirst().getReferer());
      assertEquals("203.0.113.9", actualData.getFirst().getIpAddress());
      assertEquals("JP", actualData.getFirst().getCountry());
      assertEquals("Tokyo", actualData.getFirst().getRegion());
      assertEquals(1L, actualData.getFirst().getCreatedBy());
      assertEquals(transactionNow, actualData.getFirst().getCreatedAt());
    }

    @Test
    @Order(2)
    @DisplayName("異常系：任意項目（referer・country・region）が未設定の場合、空文字で登録されること")
    void insert_withoutOptionalValues() {
      insertAccountAndPhoto();
      PhotoViewLog insertLog =
          PhotoViewLog.builder()
              .photoAccountNo(1L)
              .photoNo(1L)
              .accountNo(0L)
              .referer(null)
              .ipAddress("203.0.113.9")
              .ipNetwork("203.0.113.9")
              .country(null)
              .region(null)
              .createdBy(1L)
              .build();

      Integer actualCount = photoViewLogMapper.insert(insertLog, 30);
      assertEquals(1, actualCount);

      List<PhotoViewLog> actualData = getPhotoViewLogList("photo_account_no=1");
      assertEquals(1, actualData.size());
      assertEquals("", actualData.getFirst().getReferer());
      assertEquals("", actualData.getFirst().getCountry());
      assertEquals("", actualData.getFirst().getRegion());
    }

    @Test
    @Order(3)
    @DisplayName("正常系：同じ写真・送信元IP・閲覧者の記録が時間幅内にある場合は登録せず0を返し、IP・閲覧者が異なれば登録すること")
    void insert_dedup() {
      insertAccountAndPhoto();

      assertEquals(1, photoViewLogMapper.insert(dedupLog("203.0.113.9", 0L), 30));
      assertEquals(0, photoViewLogMapper.insert(dedupLog("203.0.113.9", 0L), 30));
      assertEquals(1, photoViewLogMapper.insert(dedupLog("203.0.113.10", 0L), 30));
      assertEquals(1, photoViewLogMapper.insert(dedupLog("203.0.113.9", 1L), 30));

      assertEquals(3, getPhotoViewLogList("photo_account_no=1").size());
    }

    @Test
    @Order(5)
    @DisplayName("正常系：IPv6では同じ/64のアドレスを同じ送信元とみなして登録せず、/64が異なれば登録すること")
    void insert_dedup_ipv6Network() {
      insertAccountAndPhoto();

      assertEquals(1, photoViewLogMapper.insert(dedupLog("2001:db8:1:2::1", 0L), 30));
      // /64内でアドレスを変えても重複として扱う（アドレス単位だと統計を水増しできるため）
      assertEquals(
          0, photoViewLogMapper.insert(dedupLog("2001:db8:1:2:ffff:ffff:ffff:ffff", 0L), 30));
      assertEquals(1, photoViewLogMapper.insert(dedupLog("2001:db8:1:3::1", 0L), 30));

      List<PhotoViewLog> actual = getPhotoViewLogList("photo_account_no=1");
      assertEquals(2, actual.size());
      // 記録するIPアドレスは元のまま
      assertEquals("2001:db8:1:2::1", actual.getFirst().getIpAddress());
      assertEquals("2001:db8:1:2::/64", actual.getFirst().getIpNetwork());
    }

    @Test
    @Order(4)
    @DisplayName("正常系：同じ記録でも時間幅より前のものであれば、新たに登録すること")
    void insert_afterDedupWindow() {
      insertAccountAndPhoto();
      photoViewLogMapper.insert(dedupLog("203.0.113.9", 0L), 30);
      jdbcTemplate.update(
          "UPDATE photo.photo_view_log SET created_at = NOW() - interval '31 minutes'");

      assertEquals(1, photoViewLogMapper.insert(dedupLog("203.0.113.9", 0L), 30));
    }
  }

  @Nested
  @Order(2)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  @Sql("/sql/common/cleanup.sql")
  @Sql("/sql/mapper/PhotoViewLogMapperTest.sql")
  class delete {
    @Test
    @Order(1)
    @DisplayName("正常系：写真アカウント番号でのdelete")
    void delete_by_photoAccountNo() {
      PhotoViewLogCondition deleteCondition = PhotoViewLogCondition.byPhotoAccountNo(1L);
      Integer actual = photoViewLogMapper.delete(deleteCondition);
      assertEquals(2, actual);

      List<PhotoViewLog> actualData = getPhotoViewLogList("photo_account_no=1");
      assertEquals(0, actualData.size());

      List<PhotoViewLog> actualRestData = getPhotoViewLogList("photo_account_no<>1");
      assertEquals(1, actualRestData.size());
    }
  }

  /** 集計期間 2026-11-01 00:00 〜 2026-12-01 00:00（日本時間、終了は含まない）の集計条件を生成する */
  private ViewStatisticsGetDto viewStatisticsGetDto(
      Integer rankingLimit, Integer breakdownItemLimit) {
    return viewStatisticsGetDto(
        OffsetDateTime.of(2026, 11, 1, 0, 0, 0, 0, Consts.JST),
        OffsetDateTime.of(2026, 12, 1, 0, 0, 0, 0, Consts.JST),
        rankingLimit,
        breakdownItemLimit);
  }

  private ViewStatisticsGetDto viewStatisticsGetDto(
      OffsetDateTime fromDateTime,
      OffsetDateTime toDateTime,
      Integer rankingLimit,
      Integer breakdownItemLimit) {
    ViewStatisticsGetDto dto = new ViewStatisticsGetDto();
    dto.setFromDateTime(fromDateTime);
    dto.setToDateTime(toDateTime);
    dto.setRankingLimit(rankingLimit);
    dto.setBreakdownItemLimit(breakdownItemLimit);
    return dto;
  }

  /** 期間内の閲覧がない集計条件（2025年11月）を生成する */
  private ViewStatisticsGetDto emptyPeriodDto() {
    return viewStatisticsGetDto(
        OffsetDateTime.of(2025, 11, 1, 0, 0, 0, 0, Consts.JST),
        OffsetDateTime.of(2025, 12, 1, 0, 0, 0, 0, Consts.JST),
        100,
        5);
  }

  private void assertItem(PhotoViewCountDto actual, Long accountNo, Long photoNo, Long viewCount) {
    assertEquals(accountNo, actual.getAccountNo());
    assertEquals(ACCOUNT_IDS.get(accountNo), actual.getAccountId());
    assertEquals(ACCOUNT_NAMES.get(accountNo), actual.getAccountName());
    assertEquals(photoNo, actual.getPhotoNo());
    assertEquals("タイトル" + accountNo + photoNo, actual.getPhotoJapaneseTitle());
    assertEquals(viewCount, actual.getViewCount());
  }

  private void assertAccount(AccountViewCountDto actual, Long accountNo, Long viewCount) {
    assertEquals(accountNo, actual.getAccountNo());
    assertEquals(ACCOUNT_IDS.get(accountNo), actual.getAccountId());
    assertEquals(ACCOUNT_NAMES.get(accountNo), actual.getAccountName());
    assertEquals(viewCount, actual.getViewCount());
  }

  private static final Map<Long, String> ACCOUNT_IDS =
      Map.of(1L, "aaaaaaaa", 2L, "bbbbbbbb", 3L, "cccccccc");

  private static final Map<Long, String> ACCOUNT_NAMES =
      Map.of(1L, "AAAAAAAA", 2L, "BBBBBBBB", 3L, "CCCCCCCC");

  @Nested
  @Order(3)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  @Sql("/sql/common/cleanup.sql")
  @Sql("/sql/mapper/PhotoViewLogMapperTestViewStatistics.sql")
  class selectPhotoRanking {
    @Test
    @Order(1)
    @DisplayName("正常系：期間内の写真ごとの閲覧数を、閲覧数の多い順（同数はアカウント番号・写真番号の昇順）に取得すること")
    void selectPhotoRanking_in_period() {
      List<PhotoViewCountDto> actual =
          photoViewLogMapper.selectPhotoRanking(viewStatisticsGetDto(100, 5));
      assertEquals(10, actual.size());
      assertItem(actual.get(0), 3L, 1L, 5L);
      assertItem(actual.get(1), 2L, 1L, 4L);
      assertItem(actual.get(2), 1L, 1L, 3L);
      assertItem(actual.get(3), 1L, 2L, 2L);
      assertItem(actual.get(4), 1L, 3L, 2L);
      assertItem(actual.get(5), 1L, 4L, 1L);
      assertItem(actual.get(6), 1L, 5L, 1L);
      assertItem(actual.get(7), 1L, 6L, 1L);
      assertItem(actual.get(8), 1L, 7L, 1L);
      assertItem(actual.get(9), 2L, 2L, 1L);
    }

    @Test
    @Order(2)
    @DisplayName("正常系：取得件数の上限で上位のみに絞り込まれること")
    void selectPhotoRanking_limit() {
      List<PhotoViewCountDto> actual =
          photoViewLogMapper.selectPhotoRanking(viewStatisticsGetDto(3, 5));
      assertEquals(3, actual.size());
      assertItem(actual.get(0), 3L, 1L, 5L);
      assertItem(actual.get(1), 2L, 1L, 4L);
      assertItem(actual.get(2), 1L, 1L, 3L);
    }

    @Test
    @Order(3)
    @DisplayName("正常系：開始日時ちょうどの閲覧は含み、終了日時ちょうどの閲覧は含まないこと")
    void selectPhotoRanking_period_boundary() {
      List<PhotoViewCountDto> actual =
          photoViewLogMapper.selectPhotoRanking(
              viewStatisticsGetDto(
                  OffsetDateTime.of(2026, 10, 31, 0, 0, 0, 0, Consts.JST),
                  OffsetDateTime.of(2026, 11, 1, 0, 0, 0, 0, Consts.JST),
                  100,
                  5));
      assertEquals(1, actual.size());
      assertItem(actual.get(0), 2L, 2L, 1L);
    }

    @Test
    @Order(4)
    @DisplayName("正常系：期間内の閲覧がない場合、0件となること")
    void selectPhotoRanking_empty() {
      assertEquals(0, photoViewLogMapper.selectPhotoRanking(emptyPeriodDto()).size());
    }
  }

  @Nested
  @Order(4)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  @Sql("/sql/common/cleanup.sql")
  @Sql("/sql/mapper/PhotoViewLogMapperTestViewStatistics.sql")
  class selectAccountRanking {
    @Test
    @Order(1)
    @DisplayName("正常系：期間内の写真所有者のアカウントごとの閲覧数を、閲覧数の多い順（同数はアカウント番号の昇順）に取得すること")
    void selectAccountRanking_in_period() {
      List<AccountViewCountDto> actual =
          photoViewLogMapper.selectAccountRanking(viewStatisticsGetDto(100, 5));
      assertEquals(3, actual.size());
      assertAccount(actual.get(0), 1L, 11L);
      assertAccount(actual.get(1), 2L, 5L);
      assertAccount(actual.get(2), 3L, 5L);
    }

    @Test
    @Order(2)
    @DisplayName("正常系：取得件数の上限で上位のみに絞り込まれること")
    void selectAccountRanking_limit() {
      List<AccountViewCountDto> actual =
          photoViewLogMapper.selectAccountRanking(viewStatisticsGetDto(1, 5));
      assertEquals(1, actual.size());
      assertAccount(actual.get(0), 1L, 11L);
    }

    @Test
    @Order(3)
    @DisplayName("正常系：期間内の閲覧がない場合、0件となること")
    void selectAccountRanking_empty() {
      assertEquals(0, photoViewLogMapper.selectAccountRanking(emptyPeriodDto()).size());
    }
  }

  @Nested
  @Order(5)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  @Sql("/sql/common/cleanup.sql")
  @Sql("/sql/mapper/PhotoViewLogMapperTestViewStatistics.sql")
  class selectAccountPhotoBreakdown {
    @Test
    @Order(1)
    @DisplayName("正常系：アカウントの閲覧数の多い順に、アカウント内の閲覧数の多い写真から上位のみを取得すること")
    void selectAccountPhotoBreakdown_in_period() {
      List<PhotoViewCountDto> actual =
          photoViewLogMapper.selectAccountPhotoBreakdown(viewStatisticsGetDto(100, 5));
      assertEquals(8, actual.size());
      assertItem(actual.get(0), 1L, 1L, 3L);
      assertItem(actual.get(1), 1L, 2L, 2L);
      assertItem(actual.get(2), 1L, 3L, 2L);
      assertItem(actual.get(3), 1L, 4L, 1L);
      assertItem(actual.get(4), 1L, 5L, 1L);
      assertItem(actual.get(5), 2L, 1L, 4L);
      assertItem(actual.get(6), 2L, 2L, 1L);
      assertItem(actual.get(7), 3L, 1L, 5L);
    }

    @Test
    @Order(2)
    @DisplayName("正常系：アカウントの取得件数の上限で、上位のアカウントの内訳のみに絞り込まれること")
    void selectAccountPhotoBreakdown_ranking_limit() {
      List<PhotoViewCountDto> actual =
          photoViewLogMapper.selectAccountPhotoBreakdown(viewStatisticsGetDto(1, 5));
      assertEquals(5, actual.size());
      assertItem(actual.get(0), 1L, 1L, 3L);
      assertItem(actual.get(1), 1L, 2L, 2L);
      assertItem(actual.get(2), 1L, 3L, 2L);
      assertItem(actual.get(3), 1L, 4L, 1L);
      assertItem(actual.get(4), 1L, 5L, 1L);
    }

    @Test
    @Order(3)
    @DisplayName("正常系：アカウントごとの写真の取得件数の上限で、アカウントごとに上位の写真のみに絞り込まれること")
    void selectAccountPhotoBreakdown_item_limit() {
      List<PhotoViewCountDto> actual =
          photoViewLogMapper.selectAccountPhotoBreakdown(viewStatisticsGetDto(100, 1));
      assertEquals(3, actual.size());
      assertItem(actual.get(0), 1L, 1L, 3L);
      assertItem(actual.get(1), 2L, 1L, 4L);
      assertItem(actual.get(2), 3L, 1L, 5L);
    }

    @Test
    @Order(4)
    @DisplayName("正常系：期間内の閲覧がない場合、0件となること")
    void selectAccountPhotoBreakdown_empty() {
      assertEquals(0, photoViewLogMapper.selectAccountPhotoBreakdown(emptyPeriodDto()).size());
    }
  }

  @Nested
  @Order(6)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  @Sql("/sql/common/cleanup.sql")
  @Sql("/sql/mapper/PhotoViewLogMapperTestViewStatistics.sql")
  class selectCountryRanking {
    @Test
    @Order(1)
    @DisplayName("正常系：期間内の国ごとの閲覧数を、閲覧数の多い順（同数は国コードの昇順。未解決の空文字を含む）に全件取得すること")
    void selectCountryRanking_in_period() {
      List<CountryViewCountDto> actual =
          photoViewLogMapper.selectCountryRanking(viewStatisticsGetDto(100, 5));
      assertEquals(4, actual.size());
      assertEquals("JP", actual.get(0).getCountry());
      assertEquals(15L, actual.get(0).getViewCount());
      assertEquals("US", actual.get(1).getCountry());
      assertEquals(4L, actual.get(1).getViewCount());
      assertEquals("", actual.get(2).getCountry());
      assertEquals(1L, actual.get(2).getViewCount());
      assertEquals("GB", actual.get(3).getCountry());
      assertEquals(1L, actual.get(3).getViewCount());
    }

    @Test
    @Order(2)
    @DisplayName("正常系：期間内の閲覧がない場合、0件となること")
    void selectCountryRanking_empty() {
      assertEquals(0, photoViewLogMapper.selectCountryRanking(emptyPeriodDto()).size());
    }
  }

  @Nested
  @Order(7)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  @Sql("/sql/common/cleanup.sql")
  class deleteExpired {
    @Test
    @Order(1)
    @DisplayName("正常系：保持日数を過ぎたログだけを削除し、削除件数を返すこと")
    void deleteExpired_success() {
      insertAccountAndPhoto();
      photoViewLogMapper.insert(dedupLog("203.0.113.9", 0L), 30);
      photoViewLogMapper.insert(dedupLog("203.0.113.10", 0L), 30);
      jdbcTemplate.update(
          "UPDATE photo.photo_view_log SET created_at = NOW() - interval '400 days'"
              + " WHERE ip_address = '203.0.113.9'");

      assertEquals(1, photoViewLogMapper.deleteExpired(395));

      List<PhotoViewLog> actual = getPhotoViewLogList("photo_account_no=1");
      assertEquals(1, actual.size());
      assertEquals("203.0.113.10", actual.getFirst().getIpAddress());
    }
  }

  @Nested
  @Order(8)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class lockForDedup {
    @Test
    @Order(1)
    @DisplayName("正常系：アドバイザリロックを取得し1を返すこと")
    void lockForDedup_success() {
      assertEquals(1, photoViewLogMapper.lockForDedup("photo_view_log:1:1:203.0.113.9:0"));
    }
  }
}
