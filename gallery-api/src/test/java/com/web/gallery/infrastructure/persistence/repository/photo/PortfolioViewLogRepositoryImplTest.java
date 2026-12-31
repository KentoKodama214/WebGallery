package com.web.gallery.infrastructure.persistence.repository.photo;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.web.gallery.application.model.photo.AccountViewCountModel;
import com.web.gallery.application.model.photo.PortfolioViewCountModel;
import com.web.gallery.application.model.photo.PortfolioViewLogModel;
import com.web.gallery.application.model.photo.PortfolioViewStatisticsModel;
import com.web.gallery.application.model.photo.ViewStatisticsGetModel;
import com.web.gallery.domain.constant.Consts;
import com.web.gallery.domain.model.account.AccountNo;
import com.web.gallery.domain.model.common.AccessLogDedupWindowMinutes;
import com.web.gallery.domain.model.common.AccessLogRetentionDays;
import com.web.gallery.domain.model.common.Country;
import com.web.gallery.domain.model.common.IpAddress;
import com.web.gallery.domain.model.common.IpGeoLocation;
import com.web.gallery.domain.model.common.Referer;
import com.web.gallery.domain.model.common.Region;
import com.web.gallery.domain.model.photo.PortfolioNo;
import com.web.gallery.infrastructure.persistence.dto.photo.AccountViewCountDto;
import com.web.gallery.infrastructure.persistence.dto.photo.CountryViewCountDto;
import com.web.gallery.infrastructure.persistence.dto.photo.PortfolioViewCountDto;
import com.web.gallery.infrastructure.persistence.dto.photo.ViewStatisticsGetDto;
import com.web.gallery.infrastructure.persistence.entity.photo.PortfolioViewLog;
import com.web.gallery.infrastructure.persistence.mapper.photo.PortfolioViewLogMapper;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.context.ActiveProfiles;

@ActiveProfiles("test")
@ExtendWith(MockitoExtension.class)
public class PortfolioViewLogRepositoryImplTest {
  @InjectMocks private PortfolioViewLogRepositoryImpl portfolioViewLogRepositoryImpl;

  @Mock private PortfolioViewLogMapper portfolioViewLogMapper;

  private PortfolioViewLogModel.PortfolioViewLogModelBuilder requiredFieldsBuilder() {
    return PortfolioViewLogModel.builder()
        .portfolioAccountNo(new AccountNo(1L))
        .portfolioNo(new PortfolioNo(2L))
        .referer(new Referer(""))
        .ipAddress(new IpAddress("127.0.0.1"))
        .geoLocation(IpGeoLocation.empty());
  }

  @Nested
  @Order(1)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class saveIfPublished {
    @Test
    @Order(1)
    @DisplayName("正常系：必須項目のみ指定した場合、未ログイン閲覧者アカウント番号は0、国・地域は空文字へ変換して登録し、trueを返すこと")
    void saveIfPublished_requiredFieldsOnly() {
      ArgumentCaptor<PortfolioViewLog> captor = ArgumentCaptor.forClass(PortfolioViewLog.class);
      doReturn(1).when(portfolioViewLogMapper).insertIfPublished(captor.capture(), eq(30));

      Boolean actual =
          portfolioViewLogRepositoryImpl.saveIfPublished(
              requiredFieldsBuilder().build(), new AccessLogDedupWindowMinutes(30));

      assertTrue(actual);
      PortfolioViewLog entity = captor.getValue();
      assertEquals(1L, entity.getPortfolioAccountNo());
      assertEquals(2L, entity.getPortfolioNo());
      assertEquals(0L, entity.getAccountNo());
      assertEquals("", entity.getReferer());
      assertEquals("127.0.0.1", entity.getIpAddress());
      assertEquals("", entity.getCountry());
      assertEquals("", entity.getRegion());
      assertEquals(1L, entity.getCreatedBy());
    }

    @Test
    @Order(2)
    @DisplayName("正常系：全項目指定した場合、そのままEntityへ変換して登録すること")
    void saveIfPublished_allFieldsSet() {
      ArgumentCaptor<PortfolioViewLog> captor = ArgumentCaptor.forClass(PortfolioViewLog.class);
      doReturn(1).when(portfolioViewLogMapper).insertIfPublished(captor.capture(), eq(30));

      portfolioViewLogRepositoryImpl.saveIfPublished(
          requiredFieldsBuilder()
              .accountNo(new AccountNo(3L))
              .referer(new Referer("https://example.com/"))
              .geoLocation(new IpGeoLocation(new Country("JP"), new Region("Tokyo")))
              .build(),
          new AccessLogDedupWindowMinutes(30));

      PortfolioViewLog entity = captor.getValue();
      assertEquals(3L, entity.getAccountNo());
      assertEquals("https://example.com/", entity.getReferer());
      assertEquals("JP", entity.getCountry());
      assertEquals("Tokyo", entity.getRegion());
    }

    @Test
    @Order(3)
    @DisplayName("正常系：公開中でなく登録されなかった（登録件数0）場合、falseを返すこと")
    void saveIfPublished_not_published() {
      doReturn(0)
          .when(portfolioViewLogMapper)
          .insertIfPublished(any(PortfolioViewLog.class), eq(30));

      assertFalse(
          portfolioViewLogRepositoryImpl.saveIfPublished(
              requiredFieldsBuilder().build(), new AccessLogDedupWindowMinutes(30)));
    }
  }

  private PortfolioViewCountDto portfolioViewCountDto(
      Long accountNo, Long portfolioNo, String title, Long viewCount) {
    PortfolioViewCountDto dto = new PortfolioViewCountDto();
    dto.setAccountNo(accountNo);
    dto.setAccountId("aaaaaaaa");
    dto.setAccountName("AAAAAAAA");
    dto.setPortfolioNo(portfolioNo);
    dto.setPortfolioTheme(title);
    dto.setViewCount(viewCount);
    return dto;
  }

  @Nested
  @Order(2)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class getViewStatistics {
    private final ViewStatisticsGetModel model =
        ViewStatisticsGetModel.builder()
            .fromDateTime(OffsetDateTime.of(2026, 11, 1, 0, 0, 0, 0, Consts.JST))
            .toDateTime(OffsetDateTime.of(2026, 12, 1, 0, 0, 0, 0, Consts.JST))
            .build();

    @Test
    @Order(1)
    @DisplayName("正常系：4つの集計結果がそれぞれModelへ変換され、全ての集計に同じ集計条件が渡されること")
    void getViewStatistics_success() {
      AccountViewCountDto accountDto = new AccountViewCountDto();
      accountDto.setAccountNo(1L);
      accountDto.setAccountId("aaaaaaaa");
      accountDto.setAccountName("AAAAAAAA");
      accountDto.setViewCount(5L);
      CountryViewCountDto countryDto = new CountryViewCountDto();
      countryDto.setCountry("");
      countryDto.setViewCount(5L);
      ArgumentCaptor<ViewStatisticsGetDto> captor =
          ArgumentCaptor.forClass(ViewStatisticsGetDto.class);
      doReturn(List.of(portfolioViewCountDto(1L, 2L, "テーマ", 3L)))
          .when(portfolioViewLogMapper)
          .selectPortfolioRanking(captor.capture());
      doReturn(List.of(accountDto))
          .when(portfolioViewLogMapper)
          .selectAccountRanking(captor.capture());
      doReturn(
              List.of(
                  portfolioViewCountDto(1L, 3L, "テーマ2", 2L),
                  portfolioViewCountDto(1L, 2L, "テーマ", 3L)))
          .when(portfolioViewLogMapper)
          .selectAccountPortfolioBreakdown(captor.capture());
      doReturn(List.of(countryDto))
          .when(portfolioViewLogMapper)
          .selectCountryRanking(captor.capture());

      PortfolioViewStatisticsModel actual = portfolioViewLogRepositoryImpl.getViewStatistics(model);

      assertEquals(1, actual.getPortfolioRanking().size());
      PortfolioViewCountModel item = actual.getPortfolioRanking().get(0);
      assertEquals(1L, item.getAccountNo().value());
      assertEquals("aaaaaaaa", item.getAccountId().value());
      assertEquals("AAAAAAAA", item.getAccountName().value());
      assertEquals(2L, item.getPortfolioNo().value());
      assertEquals("テーマ", item.getPortfolioTheme().value());
      assertEquals(3L, item.getViewCount().value());

      assertEquals(1, actual.getAccountRanking().size());
      AccountViewCountModel account = actual.getAccountRanking().get(0);
      assertEquals(1L, account.getAccountNo().value());
      assertEquals("aaaaaaaa", account.getAccountId().value());
      assertEquals("AAAAAAAA", account.getAccountName().value());
      assertEquals(5L, account.getViewCount().value());

      // 内訳はMapperから返った順のまま保持する
      assertEquals(2, actual.getAccountPortfolioBreakdown().size());
      assertEquals(3L, actual.getAccountPortfolioBreakdown().get(0).getPortfolioNo().value());
      assertEquals(2L, actual.getAccountPortfolioBreakdown().get(1).getPortfolioNo().value());

      assertEquals(1, actual.getCountryRanking().size());
      assertEquals("", actual.getCountryRanking().get(0).getCountry().value());
      assertEquals(5L, actual.getCountryRanking().get(0).getViewCount().value());

      assertEquals(4, captor.getAllValues().size());
      for (ViewStatisticsGetDto dto : captor.getAllValues()) {
        assertEquals(model.getFromDateTime(), dto.getFromDateTime());
        assertEquals(model.getToDateTime(), dto.getToDateTime());
        assertEquals(Consts.VIEW_STATISTICS_RANKING_LIMIT, dto.getRankingLimit());
        assertEquals(Consts.VIEW_STATISTICS_BREAKDOWN_ITEM_LIMIT, dto.getBreakdownItemLimit());
      }
    }

    @Test
    @Order(2)
    @DisplayName("正常系：集計結果がいずれも0件の場合、空のModelListとなること")
    void getViewStatistics_empty() {
      doReturn(List.of()).when(portfolioViewLogMapper).selectPortfolioRanking(any());
      doReturn(List.of()).when(portfolioViewLogMapper).selectAccountRanking(any());
      doReturn(List.of()).when(portfolioViewLogMapper).selectAccountPortfolioBreakdown(any());
      doReturn(List.of()).when(portfolioViewLogMapper).selectCountryRanking(any());

      PortfolioViewStatisticsModel actual = portfolioViewLogRepositoryImpl.getViewStatistics(model);

      assertTrue(actual.getPortfolioRanking().isEmpty());
      assertTrue(actual.getAccountRanking().isEmpty());
      assertTrue(actual.getAccountPortfolioBreakdown().isEmpty());
      assertTrue(actual.getCountryRanking().isEmpty());
    }
  }

  @Nested
  @Order(3)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class deleteExpired {
    @Test
    @Order(1)
    @DisplayName("正常系：保持日数を渡してMapperで削除し、削除件数を返すこと")
    void deleteExpired_success() {
      doReturn(5).when(portfolioViewLogMapper).deleteExpired(395);

      assertEquals(
          5, portfolioViewLogRepositoryImpl.deleteExpired(new AccessLogRetentionDays(395)));
      verify(portfolioViewLogMapper, times(1)).deleteExpired(395);
    }
  }
}
