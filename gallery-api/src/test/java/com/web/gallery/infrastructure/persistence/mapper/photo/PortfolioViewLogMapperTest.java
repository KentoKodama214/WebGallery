package com.web.gallery.infrastructure.persistence.mapper.photo;

import static org.junit.jupiter.api.Assertions.*;

import com.web.gallery.domain.constant.Consts;
import com.web.gallery.infrastructure.persistence.dto.photo.AccountViewCountDto;
import com.web.gallery.infrastructure.persistence.dto.photo.CountryViewCountDto;
import com.web.gallery.infrastructure.persistence.dto.photo.PortfolioViewCountDto;
import com.web.gallery.infrastructure.persistence.dto.photo.ViewStatisticsGetDto;
import com.web.gallery.infrastructure.persistence.entity.photo.PortfolioViewLog;
import com.web.gallery.infrastructure.persistence.entity.photo.PortfolioViewLogCondition;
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
public class PortfolioViewLogMapperTest {
  @Autowired private PortfolioViewLogMapper portfolioViewLogMapper;

  @Autowired private JdbcTemplate jdbcTemplate;

  private List<PortfolioViewLog> getPortfolioViewLogList(String condition) {
    return jdbcTemplate.query(
        "SELECT * FROM photo.portfolio_view_log WHERE "
            + condition
            + " ORDER BY portfolio_view_log_no",
        (rs, rowNum) ->
            PortfolioViewLog.builder()
                .portfolioViewLogNo(rs.getLong("portfolio_view_log_no"))
                .portfolioAccountNo(rs.getLong("portfolio_account_no"))
                .portfolioNo(rs.getLong("portfolio_no"))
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

  private PortfolioViewLog.PortfolioViewLogBuilder baseLog(
      Long portfolioAccountNo, Long portfolioNo) {
    return PortfolioViewLog.builder()
        .portfolioAccountNo(portfolioAccountNo)
        .portfolioNo(portfolioNo)
        .accountNo(2L)
        .referer("https://example.com/")
        .ipAddress("203.0.113.9")
        .ipNetwork("203.0.113.9")
        .country("JP")
        .region("Tokyo")
        .createdBy(portfolioAccountNo);
  }

  @Nested
  @Order(1)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  @Sql("/sql/common/cleanup.sql")
  @Sql("/sql/mapper/PortfolioViewLogMapperTest.sql")
  class insertIfPublished {
    @Test
    @Order(1)
    @DisplayName("正常系：公開中のポートフォリオの場合、全項目がそのまま登録されること")
    void insertIfPublished_published() {
      OffsetDateTime transactionNow =
          jdbcTemplate.queryForObject("SELECT NOW()", OffsetDateTime.class);
      Integer actualCount = portfolioViewLogMapper.insertIfPublished(baseLog(1L, 3L).build(), 30);
      assertEquals(1, actualCount);

      List<PortfolioViewLog> actualData =
          getPortfolioViewLogList("portfolio_account_no=1 AND portfolio_no=3");
      assertEquals(2, actualData.size());
      PortfolioViewLog actual = actualData.getLast();
      assertEquals(1L, actual.getPortfolioAccountNo());
      assertEquals(3L, actual.getPortfolioNo());
      assertEquals(2L, actual.getAccountNo());
      assertEquals("https://example.com/", actual.getReferer());
      assertEquals("203.0.113.9", actual.getIpAddress());
      assertEquals("JP", actual.getCountry());
      assertEquals("Tokyo", actual.getRegion());
      assertEquals(1L, actual.getCreatedBy());
      assertEquals(transactionNow, actual.getCreatedAt());
    }

    @Test
    @Order(2)
    @DisplayName("正常系：任意項目（referer・country・region）が未設定の場合、空文字で登録されること")
    void insertIfPublished_withoutOptionalValues() {
      Integer actualCount =
          portfolioViewLogMapper.insertIfPublished(
              baseLog(1L, 3L).accountNo(0L).referer(null).country(null).region(null).build(), 30);
      assertEquals(1, actualCount);

      PortfolioViewLog actual =
          getPortfolioViewLogList("portfolio_account_no=1 AND portfolio_no=3").getLast();
      assertEquals(0L, actual.getAccountNo());
      assertEquals("", actual.getReferer());
      assertEquals("", actual.getCountry());
      assertEquals("", actual.getRegion());
    }

    @Test
    @Order(3)
    @DisplayName("異常系：下書きのポートフォリオの場合、登録されないこと")
    void insertIfPublished_draft() {
      Integer actualCount = portfolioViewLogMapper.insertIfPublished(baseLog(1L, 2L).build(), 30);
      assertEquals(0, actualCount);

      assertEquals(0, getPortfolioViewLogList("portfolio_account_no=1 AND portfolio_no=2").size());
    }

    @Test
    @Order(4)
    @DisplayName("異常系：存在しないポートフォリオ番号の場合、登録されないこと")
    void insertIfPublished_portfolioNo_not_found() {
      Integer actualCount = portfolioViewLogMapper.insertIfPublished(baseLog(1L, 99L).build(), 30);
      assertEquals(0, actualCount);

      assertEquals(4, getPortfolioViewLogList("1=1").size());
    }

    @Test
    @Order(5)
    @DisplayName("異常系：他のアカウントのポートフォリオ番号と組み合わせた場合、登録されないこと（アカウント番号でも絞り込むこと）")
    void insertIfPublished_portfolioAccountNo_mismatch() {
      // account_no=2 にはポートフォリオ番号3が存在しない（account_no=1 の番号3は公開中）
      Integer actualCount = portfolioViewLogMapper.insertIfPublished(baseLog(2L, 3L).build(), 30);
      assertEquals(0, actualCount);

      assertEquals(4, getPortfolioViewLogList("1=1").size());
    }

    @Test
    @Order(6)
    @DisplayName("正常系：同じポートフォリオ・送信元IP・閲覧者の記録が時間幅内にある場合は登録せず、時間幅を過ぎれば登録すること")
    void insertIfPublished_dedup() {
      assertEquals(1, portfolioViewLogMapper.insertIfPublished(baseLog(1L, 3L).build(), 30));
      assertEquals(0, portfolioViewLogMapper.insertIfPublished(baseLog(1L, 3L).build(), 30));
      assertEquals(
          1,
          portfolioViewLogMapper.insertIfPublished(
              baseLog(1L, 3L).ipAddress("203.0.113.10").ipNetwork("203.0.113.10").build(), 30));

      jdbcTemplate.update(
          "UPDATE photo.portfolio_view_log SET created_at = NOW() - interval '31 minutes'"
              + " WHERE portfolio_account_no = 1 AND portfolio_no = 3");
      assertEquals(1, portfolioViewLogMapper.insertIfPublished(baseLog(1L, 3L).build(), 30));
    }
  }

  @Nested
  @Order(2)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  @Sql("/sql/common/cleanup.sql")
  @Sql("/sql/mapper/PortfolioViewLogMapperTest.sql")
  class anonymizeViewer {
    @Test
    @Order(1)
    @DisplayName("正常系：指定アカウントが閲覧者のログだけ、閲覧者・IPアドレス・国・地域が消去されること")
    void anonymizeViewer_by_accountNo() {
      Integer actual = portfolioViewLogMapper.anonymizeViewer(2L);
      assertEquals(2, actual);

      List<PortfolioViewLog> anonymized =
          getPortfolioViewLogList("portfolio_view_log_no IN (1, 3)");
      assertEquals(2, anonymized.size());
      for (PortfolioViewLog log : anonymized) {
        assertEquals(0L, log.getAccountNo());
        assertEquals("", log.getIpAddress());
        assertEquals("", log.getCountry());
        assertEquals("", log.getRegion());
      }
      // 所有者側の分析データ（どのポートフォリオがいつ・どこから閲覧されたか）は残す
      assertEquals("https://example.com/", anonymized.getFirst().getReferer());
      assertEquals(1L, anonymized.getFirst().getPortfolioNo());

      List<PortfolioViewLog> rest = getPortfolioViewLogList("portfolio_view_log_no IN (2, 4)");
      assertEquals("203.0.113.2", rest.getFirst().getIpAddress());
      assertEquals(1L, rest.getLast().getAccountNo());
      assertEquals("203.0.113.4", rest.getLast().getIpAddress());
      assertEquals("JP", rest.getLast().getCountry());
    }
  }

  @Nested
  @Order(3)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  @Sql("/sql/common/cleanup.sql")
  @Sql("/sql/mapper/PortfolioViewLogMapperTest.sql")
  class delete {
    @Test
    @Order(1)
    @DisplayName("正常系：ポートフォリオアカウント番号でのdelete")
    void delete_by_portfolioAccountNo() {
      Integer actual =
          portfolioViewLogMapper.delete(PortfolioViewLogCondition.byPortfolioAccountNo(1L));
      assertEquals(3, actual);

      assertEquals(0, getPortfolioViewLogList("portfolio_account_no=1").size());
      assertEquals(1, getPortfolioViewLogList("portfolio_account_no<>1").size());
    }

    @Test
    @Order(2)
    @DisplayName("正常系：ポートフォリオアカウント番号・ポートフォリオ番号でのdelete（AND条件で絞り込むこと）")
    void delete_by_accountAndPortfolio() {
      Integer actual =
          portfolioViewLogMapper.delete(PortfolioViewLogCondition.byAccountAndPortfolio(1L, 1L));
      assertEquals(2, actual);

      assertEquals(0, getPortfolioViewLogList("portfolio_account_no=1 AND portfolio_no=1").size());
      // 同じアカウントの別ポートフォリオ・別アカウントの同じ番号のポートフォリオは残る
      assertEquals(1, getPortfolioViewLogList("portfolio_account_no=1 AND portfolio_no=3").size());
      assertEquals(1, getPortfolioViewLogList("portfolio_account_no=2 AND portfolio_no=1").size());
    }

    @Test
    @Order(3)
    @DisplayName("異常系：条件が1つも指定されていない場合、1件も削除しないこと")
    void delete_without_condition() {
      Integer actual = portfolioViewLogMapper.delete(PortfolioViewLogCondition.builder().build());
      assertEquals(0, actual);

      assertEquals(4, getPortfolioViewLogList("1=1").size());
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

  private void assertItem(
      PortfolioViewCountDto actual, Long accountNo, Long portfolioNo, Long viewCount) {
    assertEquals(accountNo, actual.getAccountNo());
    assertEquals(ACCOUNT_IDS.get(accountNo), actual.getAccountId());
    assertEquals(ACCOUNT_NAMES.get(accountNo), actual.getAccountName());
    assertEquals(portfolioNo, actual.getPortfolioNo());
    assertEquals("ポートフォリオ" + accountNo + portfolioNo, actual.getPortfolioTheme());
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
  @Order(4)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  @Sql("/sql/common/cleanup.sql")
  @Sql("/sql/mapper/PortfolioViewLogMapperTestViewStatistics.sql")
  class selectPortfolioRanking {
    @Test
    @Order(1)
    @DisplayName("正常系：期間内のポートフォリオごとの閲覧数を、閲覧数の多い順（同数はアカウント番号・ポートフォリオ番号の昇順）に取得すること")
    void selectPortfolioRanking_in_period() {
      List<PortfolioViewCountDto> actual =
          portfolioViewLogMapper.selectPortfolioRanking(viewStatisticsGetDto(100, 5));
      assertEquals(7, actual.size());
      assertItem(actual.get(0), 2L, 1L, 4L);
      assertItem(actual.get(1), 1L, 1L, 3L);
      assertItem(actual.get(2), 1L, 2L, 2L);
      assertItem(actual.get(3), 1L, 3L, 2L);
      assertItem(actual.get(4), 1L, 4L, 1L);
      assertItem(actual.get(5), 1L, 5L, 1L);
      assertItem(actual.get(6), 1L, 6L, 1L);
    }

    @Test
    @Order(2)
    @DisplayName("正常系：取得件数の上限で上位のみに絞り込まれること")
    void selectPortfolioRanking_limit() {
      List<PortfolioViewCountDto> actual =
          portfolioViewLogMapper.selectPortfolioRanking(viewStatisticsGetDto(3, 5));
      assertEquals(3, actual.size());
      assertItem(actual.get(0), 2L, 1L, 4L);
      assertItem(actual.get(1), 1L, 1L, 3L);
      assertItem(actual.get(2), 1L, 2L, 2L);
    }

    @Test
    @Order(3)
    @DisplayName("正常系：開始日時ちょうどの閲覧は含み、終了日時ちょうどの閲覧は含まないこと")
    void selectPortfolioRanking_period_boundary() {
      List<PortfolioViewCountDto> actual =
          portfolioViewLogMapper.selectPortfolioRanking(
              viewStatisticsGetDto(
                  OffsetDateTime.of(2026, 10, 31, 0, 0, 0, 0, Consts.JST),
                  OffsetDateTime.of(2026, 11, 1, 0, 0, 0, 0, Consts.JST),
                  100,
                  5));
      assertEquals(1, actual.size());
      assertItem(actual.get(0), 2L, 1L, 1L);
    }

    @Test
    @Order(4)
    @DisplayName("正常系：期間内の閲覧がない場合、0件となること")
    void selectPortfolioRanking_empty() {
      assertEquals(0, portfolioViewLogMapper.selectPortfolioRanking(emptyPeriodDto()).size());
    }
  }

  @Nested
  @Order(5)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  @Sql("/sql/common/cleanup.sql")
  @Sql("/sql/mapper/PortfolioViewLogMapperTestViewStatistics.sql")
  class selectAccountRanking {
    @Test
    @Order(1)
    @DisplayName("正常系：期間内のポートフォリオ所有者のアカウントごとの閲覧数を、閲覧数の多い順（同数はアカウント番号の昇順）に取得すること")
    void selectAccountRanking_in_period() {
      List<AccountViewCountDto> actual =
          portfolioViewLogMapper.selectAccountRanking(viewStatisticsGetDto(100, 5));
      assertEquals(2, actual.size());
      assertAccount(actual.get(0), 1L, 10L);
      assertAccount(actual.get(1), 2L, 4L);
    }

    @Test
    @Order(2)
    @DisplayName("正常系：取得件数の上限で上位のみに絞り込まれること")
    void selectAccountRanking_limit() {
      List<AccountViewCountDto> actual =
          portfolioViewLogMapper.selectAccountRanking(viewStatisticsGetDto(1, 5));
      assertEquals(1, actual.size());
      assertAccount(actual.get(0), 1L, 10L);
    }

    @Test
    @Order(3)
    @DisplayName("正常系：期間内の閲覧がない場合、0件となること")
    void selectAccountRanking_empty() {
      assertEquals(0, portfolioViewLogMapper.selectAccountRanking(emptyPeriodDto()).size());
    }
  }

  @Nested
  @Order(6)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  @Sql("/sql/common/cleanup.sql")
  @Sql("/sql/mapper/PortfolioViewLogMapperTestViewStatistics.sql")
  class selectAccountPortfolioBreakdown {
    @Test
    @Order(1)
    @DisplayName("正常系：アカウントの閲覧数の多い順に、アカウント内の閲覧数の多いポートフォリオから上位のみを取得すること")
    void selectAccountPortfolioBreakdown_in_period() {
      List<PortfolioViewCountDto> actual =
          portfolioViewLogMapper.selectAccountPortfolioBreakdown(viewStatisticsGetDto(100, 5));
      assertEquals(6, actual.size());
      assertItem(actual.get(0), 1L, 1L, 3L);
      assertItem(actual.get(1), 1L, 2L, 2L);
      assertItem(actual.get(2), 1L, 3L, 2L);
      assertItem(actual.get(3), 1L, 4L, 1L);
      assertItem(actual.get(4), 1L, 5L, 1L);
      assertItem(actual.get(5), 2L, 1L, 4L);
    }

    @Test
    @Order(2)
    @DisplayName("正常系：アカウントの取得件数の上限で、上位のアカウントの内訳のみに絞り込まれること")
    void selectAccountPortfolioBreakdown_ranking_limit() {
      List<PortfolioViewCountDto> actual =
          portfolioViewLogMapper.selectAccountPortfolioBreakdown(viewStatisticsGetDto(1, 5));
      assertEquals(5, actual.size());
      assertItem(actual.get(0), 1L, 1L, 3L);
      assertItem(actual.get(1), 1L, 2L, 2L);
      assertItem(actual.get(2), 1L, 3L, 2L);
      assertItem(actual.get(3), 1L, 4L, 1L);
      assertItem(actual.get(4), 1L, 5L, 1L);
    }

    @Test
    @Order(3)
    @DisplayName("正常系：アカウントごとのポートフォリオの取得件数の上限で、アカウントごとに上位のポートフォリオのみに絞り込まれること")
    void selectAccountPortfolioBreakdown_item_limit() {
      List<PortfolioViewCountDto> actual =
          portfolioViewLogMapper.selectAccountPortfolioBreakdown(viewStatisticsGetDto(100, 1));
      assertEquals(2, actual.size());
      assertItem(actual.get(0), 1L, 1L, 3L);
      assertItem(actual.get(1), 2L, 1L, 4L);
    }

    @Test
    @Order(4)
    @DisplayName("正常系：期間内の閲覧がない場合、0件となること")
    void selectAccountPortfolioBreakdown_empty() {
      assertEquals(
          0, portfolioViewLogMapper.selectAccountPortfolioBreakdown(emptyPeriodDto()).size());
    }
  }

  @Nested
  @Order(7)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  @Sql("/sql/common/cleanup.sql")
  @Sql("/sql/mapper/PortfolioViewLogMapperTestViewStatistics.sql")
  class selectCountryRanking {
    @Test
    @Order(1)
    @DisplayName("正常系：期間内の国ごとの閲覧数を、閲覧数の多い順（同数は国コードの昇順。未解決の空文字を含む）に全件取得すること")
    void selectCountryRanking_in_period() {
      List<CountryViewCountDto> actual =
          portfolioViewLogMapper.selectCountryRanking(viewStatisticsGetDto(100, 5));
      assertEquals(3, actual.size());
      assertEquals("JP", actual.get(0).getCountry());
      assertEquals(10L, actual.get(0).getViewCount());
      assertEquals("US", actual.get(1).getCountry());
      assertEquals(3L, actual.get(1).getViewCount());
      assertEquals("", actual.get(2).getCountry());
      assertEquals(1L, actual.get(2).getViewCount());
    }

    @Test
    @Order(2)
    @DisplayName("正常系：期間内の閲覧がない場合、0件となること")
    void selectCountryRanking_empty() {
      assertEquals(0, portfolioViewLogMapper.selectCountryRanking(emptyPeriodDto()).size());
    }
  }

  @Nested
  @Order(8)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  @Sql("/sql/common/cleanup.sql")
  @Sql("/sql/mapper/PortfolioViewLogMapperTest.sql")
  class deleteExpired {
    @Test
    @Order(1)
    @DisplayName("正常系：保持日数を過ぎたログだけを削除し、削除件数を返すこと")
    void deleteExpired_success() {
      // フィクスチャの閲覧日時を現在に揃えたうえで、1件だけ保持日数より前にする
      jdbcTemplate.update("UPDATE photo.portfolio_view_log SET created_at = NOW()");
      Integer before = getPortfolioViewLogList("1=1").size();
      jdbcTemplate.update(
          "UPDATE photo.portfolio_view_log SET created_at = NOW() - interval '400 days'"
              + " WHERE portfolio_view_log_no = (SELECT MIN(portfolio_view_log_no)"
              + " FROM photo.portfolio_view_log)");

      assertEquals(1, portfolioViewLogMapper.deleteExpired(395));

      assertEquals(before - 1, getPortfolioViewLogList("1=1").size());
    }
  }

  @Nested
  @Order(9)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class lockForDedup {
    @Test
    @Order(1)
    @DisplayName("正常系：アドバイザリロックを取得し1を返すこと")
    void lockForDedup_success() {
      assertEquals(1, portfolioViewLogMapper.lockForDedup("portfolio_view_log:1:3:203.0.113.9:2"));
    }
  }
}
