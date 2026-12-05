package com.web.gallery.infrastructure.persistence.mapper.photo;

import static org.junit.jupiter.api.Assertions.*;

import com.web.gallery.infrastructure.persistence.entity.photo.PortfolioViewLog;
import com.web.gallery.infrastructure.persistence.entity.photo.PortfolioViewLogCondition;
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
      Integer actualCount = portfolioViewLogMapper.insertIfPublished(baseLog(1L, 3L).build());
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
              baseLog(1L, 3L).accountNo(0L).referer(null).country(null).region(null).build());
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
      Integer actualCount = portfolioViewLogMapper.insertIfPublished(baseLog(1L, 2L).build());
      assertEquals(0, actualCount);

      assertEquals(0, getPortfolioViewLogList("portfolio_account_no=1 AND portfolio_no=2").size());
    }

    @Test
    @Order(4)
    @DisplayName("異常系：存在しないポートフォリオ番号の場合、登録されないこと")
    void insertIfPublished_portfolioNo_not_found() {
      Integer actualCount = portfolioViewLogMapper.insertIfPublished(baseLog(1L, 99L).build());
      assertEquals(0, actualCount);

      assertEquals(4, getPortfolioViewLogList("1=1").size());
    }

    @Test
    @Order(5)
    @DisplayName("異常系：他のアカウントのポートフォリオ番号と組み合わせた場合、登録されないこと（アカウント番号でも絞り込むこと）")
    void insertIfPublished_portfolioAccountNo_mismatch() {
      // account_no=2 にはポートフォリオ番号3が存在しない（account_no=1 の番号3は公開中）
      Integer actualCount = portfolioViewLogMapper.insertIfPublished(baseLog(2L, 3L).build());
      assertEquals(0, actualCount);

      assertEquals(4, getPortfolioViewLogList("1=1").size());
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
}
